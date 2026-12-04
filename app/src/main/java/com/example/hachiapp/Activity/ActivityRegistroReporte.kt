package com.example.hachiapp.Activity

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import androidx.cardview.widget.CardView
import androidx.core.content.FileProvider
import java.io.File
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.SeekBar
import android.widget.ArrayAdapter
import android.view.ViewGroup
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
//Dependencias de Cloudinary
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.example.hachiapp.BD.CloudinaryManager
import com.example.hachiapp.BD.ReporteRepository
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte
// Dependencias de Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
//Dependencias de Calendario
import java.util.Calendar

class ActivityRegistroReporte : AppCompatActivity() {

    // Constantes actividad de mapa
    private val REQUEST_SELECCIONAR_UBICACION = 500

    // Modo de edición del reporte
    private var mapaPreview: GoogleMap? = null
    private var modoEdicion = false
    private var reporteId = ""
    private var reporteCargado = false

    // ── Ubicación ─────────────────────────────────────────────────────────────
    private var direccionSeleccionada = ""
    private var latitudSeleccionada = 0.0
    private var longitudSeleccionada = 0.0

    // ── Imágenes ──────────────────────────────────────────────────────────────
    private val imagenesSeleccionadas = mutableListOf<Uri>()
    private val fotosExistentes = mutableListOf<String>()
    private var guardando = false
    private var fotosRestauradas = false
    private val MAX_IMAGENES = 5
    private var fotoPendiente: Uri? = null
    private var archivoPendiente: String? = null

    // ── Scroll (fix mapa) ─────────────────────────────────────────────────────
    private lateinit var scrollViewPrincipal: ScrollView

    // ── ImageView principal ───────────────────────────────────────────────────
    private lateinit var imgPrincipal: ImageView

    // ── Seleccionar imágenes (una por una) ────────────────────────────────────
    private val seleccionarImagenes =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult //Detiene el codigo inmediatamente

            if (guardando || (modoEdicion && !reporteCargado && !fotosRestauradas)) return@registerForActivityResult

            if (fotosExistentes.size + imagenesSeleccionadas.size >= MAX_IMAGENES) {
                DialogosHachi.advertencia(this, "Límite de fotografías", "Puedes agregar hasta $MAX_IMAGENES fotografías.")
                return@registerForActivityResult
            }

            try {
                contentResolver.takePersistableUriPermission( //Otorga permisos permanentes
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) { /* ignorar */ }

            agregarFotoSeleccionada(uri)
        }

    // Captura de una fotografía de resolución completa.
    private val tomarFoto = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { exito ->
        val uri = fotoPendiente
        val archivo = archivoPendiente?.let { File(it) }
        fotoPendiente = null
        archivoPendiente = null

        if (exito && uri != null && archivo != null && archivo.length() > 0L) {
            if (!agregarFotoSeleccionada(uri)) archivo.delete()
        } else {
            archivo?.delete()
            if (exito) {
                DialogosHachi.error(this, "Fotografía no disponible",
                    "No se pudo recuperar la fotografía. Intenta nuevamente.")
            }
        }
    }

    private val permisoCamara = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) abrirCamara()
        else DialogosHachi.advertencia(this, "Permiso de cámara",
            "Autoriza el acceso a la cámara o elige una imagen existente.")
    }

    private fun agregarFotoSeleccionada(uri: Uri): Boolean {
        if (guardando || (modoEdicion && !reporteCargado && !fotosRestauradas)) return false
        if (fotosExistentes.size + imagenesSeleccionadas.size >= MAX_IMAGENES) {
            DialogosHachi.advertencia(this, "Límite de fotografías",
                "Puedes agregar hasta $MAX_IMAGENES fotografías.")
            return false
        }
        imagenesSeleccionadas.add(uri)
        actualizarMiniaturas()
        // Mostrar la fotografía recién agregada, sin eliminar las anteriores.
        imgPrincipal.scaleType = ImageView.ScaleType.CENTER_CROP
        Glide.with(this).load(uri).centerCrop().into(imgPrincipal)
        return true
    }

    private fun solicitarCamara() {
        val permisos = packageManager.getPackageInfo(
            packageName, PackageManager.GET_PERMISSIONS
        ).requestedPermissions.orEmpty()
        if (Manifest.permission.CAMERA in permisos &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) !=
            PackageManager.PERMISSION_GRANTED) {
            permisoCamara.launch(Manifest.permission.CAMERA)
        } else {
            abrirCamara()
        }
    }

    private fun abrirCamara() {
        if (guardando || (modoEdicion && !reporteCargado && !fotosRestauradas)) return
        if (fotosExistentes.size + imagenesSeleccionadas.size >= MAX_IMAGENES) {
            DialogosHachi.advertencia(this, "Límite de fotografías",
                "Puedes agregar hasta $MAX_IMAGENES fotografías.")
            return
        }
        try {
            // Reutilizar la carpeta autorizada por el FileProvider de avistamientos.
            val carpeta = File(cacheDir, "avistamientos")
            if (!carpeta.isDirectory && !carpeta.mkdirs()) {
                throw java.io.IOException("No se pudo crear la carpeta")
            }
            val archivo = File.createTempFile("reporte_", ".jpg", carpeta)
            archivoPendiente = archivo.absolutePath
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", archivo)
            fotoPendiente = uri
            tomarFoto.launch(uri)
        } catch (_: Exception) {
            archivoPendiente?.let { File(it).delete() }
            archivoPendiente = null
            fotoPendiente = null
            DialogosHachi.error(this, "No se pudo abrir la cámara",
                "Comprueba que el dispositivo tenga una aplicación de cámara o elige una imagen de la galería.")
        }
    }

    private fun mostrarOpcionesFoto() {
        if (guardando || (modoEdicion && !reporteCargado)) return
        val vista = LayoutInflater.from(this).inflate(R.layout.dialog_seleccionar_foto, null)
        vista.findViewById<LinearLayout>(R.id.contenedorSeleccionFoto).background =
            GradientDrawable().apply {
                setColor(Color.parseColor("#FFF6EC"))
                cornerRadius = 24f * resources.displayMetrics.density
            }
        val dialogo = AlertDialog.Builder(this).setView(vista).create()
        vista.findViewById<CardView>(R.id.btnTomarFoto).setOnClickListener {
            dialogo.dismiss()
            solicitarCamara()
        }
        vista.findViewById<CardView>(R.id.btnElegirGaleria).setOnClickListener {
            dialogo.dismiss()
            seleccionarImagenes.launch(arrayOf("image/*"))
        }
        vista.findViewById<Button>(R.id.btnCancelarFoto).setOnClickListener {
            dialogo.dismiss()
        }
        dialogo.show()
        dialogo.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    // ── Referencias a vistas de XML ──────────────────────────────────────────────────
    private lateinit var btnGuardar: View
    private lateinit var etNombreMascota: EditText
    private lateinit var etRazaMascota: EditText
    private lateinit var etColorMascota: EditText
    private lateinit var etTamanoMascota: EditText
    private lateinit var etDescripcion: EditText
    private lateinit var etNotaAdicional: EditText
    private lateinit var etRecompensa: EditText
    private lateinit var spinnerTipoMascota: Spinner
    private lateinit var spinnerEdad: Spinner
    private lateinit var spinnerEstado: Spinner
    private lateinit var tvFecha: TextView
    private lateinit var tvDireccionSeleccionada: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_registro_reporte)

        modoEdicion = intent.getBooleanExtra("modoEdicion", false)
        reporteId = intent.getStringExtra("reporteId") ?: ""

        CloudinaryManager.init(this)
        if (savedInstanceState != null) {
            latitudSeleccionada = savedInstanceState.getDouble("latitudReporte")
            longitudSeleccionada = savedInstanceState.getDouble("longitudReporte")
            direccionSeleccionada = savedInstanceState.getString("direccionReporte").orEmpty()
            fotoPendiente = savedInstanceState.getString("fotoCamaraReporte")?.let { Uri.parse(it) }
            archivoPendiente = savedInstanceState.getString("archivoCamaraReporte")
        }

        // ── ScrollView ────────────────────────────────────────────────────────
        scrollViewPrincipal = findViewById(R.id.scrollViewPrincipal)

        // ── Configurar el card del mapa para abrir la actividad de selección ───
        val cardMapa = findViewById<View>(R.id.cardMapa)
        cardMapa.setOnClickListener {
            if (guardando || (modoEdicion && !reporteCargado)) return@setOnClickListener
            val intent = Intent(this, SeleccionarUbicacionActivity::class.java)
            // Enviar ubicación actual si existe (para mostrar el marcador existente)
            intent.putExtra("latitud", latitudSeleccionada)
            intent.putExtra("longitud", longitudSeleccionada)
            startActivityForResult(intent, REQUEST_SELECCIONAR_UBICACION)
        }

        // Configurar el TouchListener para el scroll (evita conflictos)
        findViewById<View>(R.id.btnCambiarUbicacion).setOnClickListener { cardMapa.performClick() }
        configurarMapaPreview()
        val mapTouchContainer = findViewById<View>(R.id.mapTouchContainer)
        mapTouchContainer.setOnTouchListener { _, event ->
            when (event.action) {
                //Ocurre cuando el usuario pone el dedo sobre la pantalla.
                MotionEvent.ACTION_DOWN,
                    //Ocurre cuando mueve el dedo sin levantarlo.
                MotionEvent.ACTION_MOVE ->
                    // De esta manera el usuario puede volver a desplazarse normalmente por la pantalla.
                    scrollViewPrincipal.requestDisallowInterceptTouchEvent(true)

                //Ocurre cuando el usuario levanta el dedo
                MotionEvent.ACTION_UP,
                    //Ocurre cuando Android cancela el evento actual.
                MotionEvent.ACTION_CANCEL ->
                    scrollViewPrincipal.requestDisallowInterceptTouchEvent(false)
            }
            /// Devuelve false para indicar que el evento no ha sido consumido completamente.
            false
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // ── Campos del XML ────────────────────────────────────────────────────
        etNombreMascota = findViewById(R.id.etNombreMascota)
        etRazaMascota = findViewById(R.id.etRazaMascota)
        etColorMascota = findViewById(R.id.etColorMascota)
        etTamanoMascota = findViewById(R.id.etTamano)
        etDescripcion = findViewById(R.id.etDescripcion)
        etNotaAdicional = findViewById(R.id.etNotaAdicional)
        etRecompensa = findViewById(R.id.etRecompensa)
        spinnerTipoMascota = findViewById(R.id.spinnerTipoMascota)
        spinnerEdad = findViewById(R.id.spinnerEdad)
        spinnerEstado = findViewById(R.id.spinnerEstado)
        tvFecha = findViewById(R.id.tvFecha)
        tvDireccionSeleccionada = findViewById(R.id.tvDireccionSeleccionada)
        imgPrincipal = findViewById(R.id.btnFotoReporte)

        val btnCalendario = findViewById<ImageButton>(R.id.btnCalendario)
        val viewColorPreview = findViewById<View>(R.id.viewColorPreview)
        btnGuardar = findViewById(R.id.btnRealizarReporte)

        configurarMenu(spinnerTipoMascota, R.array.tipos_mascota, "Selecciona el tipo")

        // Seleccionar los estados según el modo del formulario
                val estadosDisponibles = if (modoEdicion) {
                    R.array.estados_mascota_edicion
                } else {
                    R.array.estados_mascota
                }

                configurarMenu(
                    spinnerEstado,
                    estadosDisponibles,
                    "Selecciona el estado"
                )

        if (!modoEdicion && savedInstanceState == null) {
            seleccionarOpcion(spinnerEstado, "Perdido")
        }
        configurarBarras()
        spinnerTipoMascota.setOnItemSelectedListener(spinnerItemSelectedListener)
        spinnerEdad.setOnItemSelectedListener(spinnerItemSelectedListener)
        spinnerEstado.setOnItemSelectedListener(spinnerItemSelectedListener)

        // Crea un objeto de la clase ReporteRepository.
        val repository = ReporteRepository()

        // ── Paleta de colores de mascotas ──────────────────────

        val colorMap = mapOf(
            R.id.colorNegro to Pair("#1A1A1A", "Negro"),
            R.id.colorGrisOscuro to Pair("#555555", "Gris oscuro"),
            R.id.colorGrisClaro to Pair("#BBBBBB", "Gris claro"),
            R.id.colorBlanco to Pair("#FFFFFF", "Blanco"),

            R.id.colorCafeOscuro to Pair("#4E2A04", "Café oscuro"),
            R.id.colorCafe to Pair("#8B4513", "Café"),
            R.id.colorBeige to Pair("#D2B48C", "Beige"),
            R.id.colorDorado to Pair("#DAA520", "Dorado"),

            R.id.colorNaranja to Pair("#D9823B", "Naranja"),
            R.id.colorAmarillo to Pair("#F5E4C3", "Crema"),
            R.id.colorRojo to Pair("#A0522D", "Café rojizo"),
            R.id.colorRosa to Pair("#C68E58", "Canela"),

            R.id.colorAzul to Pair("#778899", "Gris azulado"),
            R.id.colorAzulClaro to Pair("#C0C0C0", "Plateado"),
            R.id.colorVerde to Pair("#633A24", "Chocolate"),
            R.id.colorVerdeClaro to Pair("#C2A679", "Arena")
        )

        // id → el id del componente del color en el XML y data el nombre del color
        for ((id, data) in colorMap) {
            findViewById<View>(id).setOnClickListener {
                val (hex, nombre) = data
                // Coloca el nombre del color seleccionado en el EditText etColorMascota.
                etColorMascota.setText(nombre)
                actualizarPaleta(colorMap, viewColorPreview, nombre)
                viewColorPreview.backgroundTintList =
                    ColorStateList.valueOf(Color.parseColor(hex))
            }
        }

        actualizarPaleta(colorMap, viewColorPreview, etColorMascota.text.toString())
        etColorMascota.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                actualizarPaleta(colorMap, viewColorPreview, s.toString())
            }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        // ── Fecha ─────────────────────────────────────────────────────────────

        btnCalendario.setOnClickListener {
            // Obtiene una instancia del calendario con la fecha actual del dispositivo.
            val cal = Calendar.getInstance()
            // Crea una ventana emergente para seleccionar una fecha.
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    // Muestra la fecha seleccionada en el TextView tvFecha.
                    tvFecha.text = "$day/${month + 1}/$year"
                    tvFecha.setTextColor(Color.BLACK)
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        // ── Botón agregar fotos ───────────────────────────────────────────────
        val btnFoto = findViewById<View>(R.id.btnFoto)
        btnFoto.setOnClickListener {
            /// Abre el selector de archivos del dispositivo y permite elegir imágenes. y de tipo image
            if (guardando || (modoEdicion && !reporteCargado)) return@setOnClickListener
            if (fotosExistentes.size + imagenesSeleccionadas.size >= MAX_IMAGENES) {
                DialogosHachi.advertencia(this, "Límite de fotografías", "Elimina una fotografía antes de agregar otra. El máximo es de $MAX_IMAGENES.")
                return@setOnClickListener
            }
            mostrarOpcionesFoto()
        }
        // Comprueba si existe información guardada previamente en savedInstanceState.
        savedInstanceState?.getParcelableArrayList<Uri>("imagenesSeleccionadas")?.let { uris ->
            imagenesSeleccionadas.addAll(uris)
            actualizarMiniaturas()
            actualizarImagenPrincipal()
        }

        savedInstanceState?.getStringArrayList("fotosExistentes")?.let {
            fotosExistentes.addAll(it)
            fotosRestauradas = true
        }

        // CONFIGURAR MODO EDICIÓN
        if (modoEdicion) {
            findViewById<TextView>(R.id.tvTituloReporte).text = "Editar reporte"

            btnGuardar.isEnabled = false

            findViewById<TextView>(R.id.GuardarReporte).text =
                "Guardar cambios"

            btnFoto.isEnabled = false

            cargarReporteExistente(viewColorPreview, colorMap)
        }

        // ── Botón guardar ─────────────────────────────────────────────────────
        btnGuardar.setOnClickListener {
            if (guardando || (modoEdicion && !reporteCargado)) return@setOnClickListener
            val nombreMascota = etNombreMascota.text.toString().trim()
            val razaMascota = etRazaMascota.text.toString().trim()
            val colorMascota = etColorMascota.text.toString().trim()
            val tamano = etTamanoMascota.text.toString().trim()
            val fechaExtravio = tvFecha.text.toString().trim()
            val descripcion = etDescripcion.text.toString().trim()
            val notaAdicional = etNotaAdicional.text.toString().trim()
            val recompensa = etRecompensa.text.toString().trim()
            val tipoMascota = spinnerTipoMascota.selectedItem?.toString().orEmpty()
            val edadMascota = spinnerEdad.selectedItem?.toString().orEmpty()
            val estadoMascota = spinnerEstado.selectedItem?.toString().orEmpty()


            // Validar los estados permitidos al crear un reporte
                        if (!modoEdicion && estadoMascota !in listOf("Perdido", "Visto")) {

                            DialogosHachi.advertencia(
                                this,
                                "Estado no válido",
                                "Un nuevo reporte debe tener el estado Perdido o Visto."
                            )

                            return@setOnClickListener
                        }


            // Validar cada campo por separado para indicar qué falta.
            val campoFaltante = when {
                nombreMascota.isBlank() -> "Nombre de la mascota" to "Escribe el nombre de la mascota."
                razaMascota.isBlank() -> "Raza requerida" to "Indica la raza de la mascota."
                colorMascota.isBlank() -> "Color requerido" to "Selecciona o escribe el color de la mascota."
                tamano.isBlank() -> "Tamaño requerido" to "Selecciona el tamaño de la mascota."
                descripcion.isBlank() -> "Descripción requerida" to "Escribe una descripción de la mascota."
                spinnerTipoMascota.selectedItemPosition <= 0 -> "Tipo requerido" to "Selecciona el tipo de mascota."
                spinnerEdad.selectedItemPosition <= 0 -> "Edad requerida" to "Selecciona la edad de la mascota."
                spinnerEstado.selectedItemPosition <= 0 -> "Estado requerido" to "Selecciona el estado de la mascota."
                fechaExtravio.isBlank() || fechaExtravio == "Fecha" || fechaExtravio == "Fecha *" ->
                    "Fecha requerida" to "Selecciona la fecha de extravío en el calendario."
                latitudSeleccionada == 0.0 && longitudSeleccionada == 0.0 ->
                    "Ubicación requerida" to "Selecciona la ubicación de la mascota en el mapa."
                else -> null
            }

            if (campoFaltante != null) {
                DialogosHachi.advertencia(this, campoFaltante.first, campoFaltante.second)
                return@setOnClickListener
            }

            val usuarioId = FirebaseAuth.getInstance().currentUser?.uid ?: run {
                DialogosHachi.advertencia(this, "Sesión requerida", "Debes iniciar sesión para guardar un reporte.")
                return@setOnClickListener
            }

            DialogosHachi.confirmar(
                this,
                if (modoEdicion) "Guardar cambios" else "Publicar reporte",
                if (modoEdicion) "¿Deseas guardar los cambios del reporte de $nombreMascota?"
                else "¿Deseas publicar el reporte de $nombreMascota?",
                if (modoEdicion) "Guardar" else "Publicar"
            ) confirmar@{
                if (guardando || (modoEdicion && !reporteCargado)) return@confirmar
                if (FirebaseAuth.getInstance().currentUser?.uid != usuarioId) {
                    DialogosHachi.advertencia(this, "Sesión requerida", "Tu sesión cambió. Vuelve a iniciar sesión e intenta nuevamente.")
                    return@confirmar
                }

                // En edición se actualiza el documento original, conservando las fotos elegidas.
                if (modoEdicion) {
                    btnGuardar.isEnabled = false
                    val datos = hashMapOf<String, Any>(
                        "nombreMascota" to nombreMascota,
                        "tipoMascota" to tipoMascota,
                        "razaMascota" to razaMascota,
                        "colorMascota" to colorMascota,
                        "tamano" to tamano,
                        "edadMascota" to edadMascota,
                        "estadoMascota" to estadoMascota,
                        "descripcion" to descripcion,
                        "notaAdicional" to notaAdicional,
                        "recompensa" to recompensa,
                        "fechaExtravio" to fechaExtravio,
                        "direccion" to direccionSeleccionada,
                        "latitud" to latitudSeleccionada,
                        "longitud" to longitudSeleccionada
                    )
                    guardando = true
                    btnFoto.isEnabled = false
                    val urlsConservadas = fotosExistentes.toList()
                    val nuevasFotos = imagenesSeleccionadas.toList()

                    subirImagenes(
                        uris = nuevasFotos,
                        usuarioId = usuarioId,
                        onComplete = { urlsNuevas ->
                            runOnUiThread {
                                datos["imagenesUrl"] = urlsConservadas + urlsNuevas
                                repository.actualizarReporte(
                                    reporteId = reporteId,
                                    datos = datos,
                                    onSuccess = {
                                        runOnUiThread {
                                            if (!isFinishing && !isDestroyed) {
                                                DialogosHachi.exito(
                                                    this,
                                                    "Reporte actualizado",
                                                    "Los cambios de tu reporte se guardaron correctamente."
                                                ) {

                                                    setResult(RESULT_OK)

                                                    val intent = Intent(
                                                        this,
                                                        ActivityHistorial::class.java
                                                    )

                                                    intent.flags =
                                                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                                                Intent.FLAG_ACTIVITY_SINGLE_TOP

                                                    startActivity(intent)

                                                    finish()
                                                }
                                            }
                                        }
                                    },
                                    onError = { e ->
                                        runOnUiThread {
                                            // Las fotos ya subidas se conservan para reintentar sin duplicar la subida.
                                            fotosExistentes.clear()
                                            fotosExistentes.addAll(urlsConservadas + urlsNuevas)
                                            imagenesSeleccionadas.clear()
                                            guardando = false
                                            btnGuardar.isEnabled = true
                                            btnFoto.isEnabled = true
                                            actualizarMiniaturas()
                                            actualizarImagenPrincipal()
                                            DialogosHachi.error(this, "Error al actualizar", "No se pudieron guardar los cambios del reporte. Intenta nuevamente.")
                                        }
                                    }
                                )
                            }
                        },
                        onFailure = { e ->
                            runOnUiThread {
                                guardando = false
                                btnGuardar.isEnabled = true
                                btnFoto.isEnabled = true
                                DialogosHachi.error(this, "Error al subir fotografías", "No se pudieron subir las fotografías. Revisa tu conexión e intenta nuevamente.")
                            }
                        }
                    )
                    return@confirmar
                }

                guardando = true
                btnFoto.isEnabled = false
                btnGuardar.isEnabled = false
                Toast.makeText(this, "Subiendo imágenes…", Toast.LENGTH_SHORT).show()

                subirImagenes(
                    uris = imagenesSeleccionadas.toList(),
                    usuarioId = usuarioId,
                    // Se ejecutará cuando todas las imágenes se hayan subido correctamente.
                    onComplete = { urlsImagenes ->
                        val reporte = Reporte(
                            usuarioId = usuarioId,
                            nombreMascota = nombreMascota,
                            tipoMascota = tipoMascota,
                            razaMascota = razaMascota,
                            colorMascota = colorMascota,
                            tamano = tamano,
                            edadMascota = edadMascota,
                            estadoMascota = estadoMascota,
                            descripcion = descripcion,
                            notaAdicional = notaAdicional,
                            recompensa = recompensa,
                            fechaExtravio = fechaExtravio,
                            direccion = direccionSeleccionada,
                            latitud = latitudSeleccionada,
                            longitud = longitudSeleccionada,
                            imagenesUrl = urlsImagenes,
                            fechaPublicacion = Timestamp.now()
                        )

                        // // Guarda el reporte en Firebase.
                        repository.guardarReporte(
                            reporte = reporte,
                            onSuccess = {
                                runOnUiThread {
                                    DialogosHachi.exito(
                                        this,
                                        "¡Reporte publicado!",
                                        "El reporte de $nombreMascota se publicó correctamente."
                                    ) { finish() }
                                }
                            },
                            onError = { e ->
                                runOnUiThread {
                                    DialogosHachi.error(this, "Error al publicar", "No se pudo guardar el reporte. Intenta nuevamente.")
                                    guardando = false
                                    btnFoto.isEnabled = true
                                    btnGuardar.isEnabled = true
                                }
                            }
                        )
                    },
                    onFailure = { e ->
                        runOnUiThread {
                            DialogosHachi.error(this, "Error al subir fotografías", "No se pudieron subir las fotografías. Revisa tu conexión e intenta nuevamente.")
                            guardando = false
                            btnFoto.isEnabled = true
                            btnGuardar.isEnabled = true
                        }
                    }
                )
            }
        }
        // ================= FOTO DE PERFIL =================

        val btnPerfil = findViewById<ImageButton>(R.id.BtnPerfil)

        btnPerfil.setOnClickListener {
            startActivity(
                Intent(
                    this,
                    ActivityPerfil::class.java
                )
            )
        }

        val usuario = FirebaseAuth.getInstance().currentUser

        if (usuario != null) {

            FirebaseFirestore.getInstance()
                .collection("usuarios")
                .document(usuario.uid)
                .get()
                .addOnSuccessListener { documento ->

                    val fotoPerfil = documento.getString("fotoPerfil")

                    if (!fotoPerfil.isNullOrEmpty()) {

                        Glide.with(this)
                            .load(fotoPerfil)
                            .transform(CircleCrop())
                            .placeholder(R.drawable.perfil)
                            .error(R.drawable.perfil)
                            .into(btnPerfil)
                    }
                }
        }
    }

    // Recuperar el documento original y rellenar los campos existentes.
    private fun cargarReporteExistente(
        viewColorPreview: View,
        colorMap: Map<Int, Pair<String, String>>
    ) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (reporteId.isBlank() || uid == null) {
            DialogosHachi.error(this, "Reporte no disponible", "No se pudo identificar el reporte o tu sesión. Regresa e intenta nuevamente.") { finish() }
            return
        }

        FirebaseFirestore.getInstance().collection("reportes")
            .document(reporteId).get()
            .addOnSuccessListener { documento ->
                val reporte = documento.toObject(Reporte::class.java)
                if (reporte == null || reporte.usuarioId != uid) {
                    DialogosHachi.error(this, "No puedes editar este reporte", "El reporte no existe o no tienes permiso para modificarlo.") { finish() }
                    return@addOnSuccessListener
                }

                etNombreMascota.setText(reporte.nombreMascota)
                etRazaMascota.setText(reporte.razaMascota)
                etColorMascota.setText(reporte.colorMascota)
                etTamanoMascota.setText(reporte.tamano)
                etDescripcion.setText(reporte.descripcion)
                etNotaAdicional.setText(reporte.notaAdicional)
                etRecompensa.setText(reporte.recompensa.trim().removePrefix("$").trim())

                seleccionarOpcion(spinnerTipoMascota, reporte.tipoMascota)
                seleccionarOpcion(spinnerEdad, reporte.edadMascota)
                restaurarBarras(reporte.tamano, reporte.edadMascota)
                seleccionarOpcion(spinnerEstado, reporte.estadoMascota)

                colorMap.values.firstOrNull {
                    it.second.equals(reporte.colorMascota, ignoreCase = true)
                }?.let {
                    viewColorPreview.backgroundTintList =
                        ColorStateList.valueOf(Color.parseColor(it.first))
                }

                tvFecha.text = reporte.fechaExtravio
                tvFecha.setTextColor(Color.BLACK)
                direccionSeleccionada = reporte.direccion
                latitudSeleccionada = reporte.latitud
                longitudSeleccionada = reporte.longitud
                tvDireccionSeleccionada.text = if (direccionSeleccionada.isNotBlank()) {
                    direccionSeleccionada
                } else if (latitudSeleccionada != 0.0 || longitudSeleccionada != 0.0) {
                    "Ubicación seleccionada (sin dirección)"
                } else {
                    "Selecciona una ubicación"
                }
                tvDireccionSeleccionada.setTextColor(Color.BLACK)

                if (!fotosRestauradas) {
                    fotosExistentes.clear()
                    fotosExistentes.addAll(reporte.imagenesUrl)
                }
                reporteCargado = true
                actualizarMapaPreview()
                actualizarMiniaturas()
                actualizarImagenPrincipal()
                findViewById<View>(R.id.btnFoto).isEnabled = true
                btnGuardar.isEnabled = true
            }
            .addOnFailureListener { e ->
                DialogosHachi.error(this, "Error al cargar el reporte", "No se pudo cargar la información. Regresa e intenta nuevamente.") { finish() }
            }
    }

    // Menús: la primera fila es solo una indicación, no una opción del desplegable.
    private fun configurarMenu(spinner: Spinner, recurso: Int, indicacion: String) {
        val opciones = listOf(indicacion) + resources.getStringArray(recurso).drop(1)
        val adaptador = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, opciones) {
            override fun areAllItemsEnabled(): Boolean = false
            override fun isEnabled(position: Int): Boolean = position != 0
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                if (position == 0) return View(context).apply {
                    layoutParams = android.widget.AbsListView.LayoutParams(1, 1)
                    visibility = View.GONE
                }
                return super.getDropDownView(position, null, parent)
            }
        }
        adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adaptador
    }

    private val tamanos = listOf("Pequeño", "Mediano", "Grande", "Muy grande")

    private fun configurarBarras() {
        val edades = resources.getStringArray(R.array.edades_mascota).drop(1)
        val edad = findViewById<SeekBar>(R.id.seekEdad)
        val tamano = findViewById<SeekBar>(R.id.seekTamano)
        edad.max = edades.lastIndex
        tamano.max = tamanos.lastIndex
        fun conectar(barra: SeekBar, elegir: (Int) -> Unit) {
            barra.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser) elegir(progress)
                }
                override fun onStartTrackingTouch(b: SeekBar) {}
                override fun onStopTrackingTouch(b: SeekBar) { elegir(b.progress) }
            })
        }
        conectar(edad) { i ->
            spinnerEdad.setSelection(i + 1)
            findViewById<TextView>(R.id.tvEdadElegida).text = if (i == edades.lastIndex) "Senior (8+ años)" else edades[i]
        }
        conectar(tamano) { i ->
            etTamanoMascota.setText(tamanos[i])
            findViewById<TextView>(R.id.tvTamanoElegido).text = tamanos[i]
        }
    }

    private fun restaurarBarras(tamano: String, edad: String) {
        val i = tamanos.indexOfFirst { it.equals(tamano, true) }
        if (i >= 0) findViewById<SeekBar>(R.id.seekTamano).progress = i
        findViewById<TextView>(R.id.tvTamanoElegido).text = tamano.ifBlank { "Selecciona una opción" }
        val e = resources.getStringArray(R.array.edades_mascota).drop(1).indexOfFirst { it.equals(edad, true) }
        if (e >= 0) findViewById<SeekBar>(R.id.seekEdad).progress = e
        findViewById<TextView>(R.id.tvEdadElegida).text = if (e >= 0 && e == resources.getStringArray(R.array.edades_mascota).size - 2) "Senior (8+ años)" else edad.ifBlank { "Selecciona una opción" }
    }

    private fun actualizarPaleta(colores: Map<Int, Pair<String, String>>, preview: View, nombre: String) {
        colores.forEach { (id, dato) ->
            val muestra = findViewById<View>(id)
            val elegido = dato.second.equals(nombre.trim(), true)
            muestra.backgroundTintList = null
            muestra.background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(Color.parseColor(dato.first))
                setStroke(dpToPx(if (elegido) 4 else 1), Color.parseColor(if (elegido) "#D79149" else "#B9A99B"))
            }
            muestra.isSelected = elegido
        }
        val hex = colores.values.firstOrNull { it.second.equals(nombre.trim(), true) }?.first ?: "#E8E0D8"
        preview.backgroundTintList = ColorStateList.valueOf(Color.parseColor(hex))
    }

    private fun configurarMapaPreview() {
        val existente = supportFragmentManager.findFragmentById(R.id.mapaVistaPrevia) as? SupportMapFragment
        val fragmento = existente ?: SupportMapFragment.newInstance(GoogleMapOptions().liteMode(true).mapToolbarEnabled(false)).also {
            supportFragmentManager.beginTransaction().replace(R.id.mapaVistaPrevia, it).commitNow()
        }
        fragmento.getMapAsync { mapa ->
            mapaPreview = mapa
            mapa.uiSettings.isMapToolbarEnabled = false
            mapa.setOnMapClickListener { findViewById<View>(R.id.cardMapa).performClick() }
            mapa.setOnMarkerClickListener { findViewById<View>(R.id.cardMapa).performClick(); true }
            actualizarMapaPreview()
        }
    }

    private fun actualizarMapaPreview() {
        val seleccionada = latitudSeleccionada != 0.0 || longitudSeleccionada != 0.0
        findViewById<View>(R.id.mapaVistaPrevia).visibility = if (seleccionada) View.VISIBLE else View.INVISIBLE
        findViewById<View>(R.id.mapTouchContainer).visibility = if (seleccionada) View.GONE else View.VISIBLE
        findViewById<View>(R.id.btnCambiarUbicacion).visibility = if (seleccionada) View.VISIBLE else View.GONE
        if (!seleccionada) return
        val punto = LatLng(latitudSeleccionada, longitudSeleccionada)
        mapaPreview?.apply {
            clear()
            addMarker(MarkerOptions().position(punto).title("Última ubicación"))
            moveCamera(CameraUpdateFactory.newLatLngZoom(punto, 16f))
        }
    }

    private fun seleccionarOpcion(spinner: Spinner, valor: String) {
        for (i in 0 until spinner.count) {
            if (spinner.getItemAtPosition(i).toString().equals(valor, ignoreCase = true)) {
                spinner.setSelection(i)
                return
            }
        }
    }

    // ── Manejar el resultado de SeleccionarUbicacionActivity ──────────────────
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        // Ejecuta primero el metodo de la clase padre AppCompatActivity.
        //Procesar correctamente el resultado
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_SELECCIONAR_UBICACION && resultCode == RESULT_OK && data != null) {
            latitudSeleccionada = data.getDoubleExtra("latitud", 0.0)
            longitudSeleccionada = data.getDoubleExtra("longitud", 0.0)
            direccionSeleccionada = data.getStringExtra("direccion") ?: ""
            actualizarMapaPreview()

            // Comprueba si la dirección obtenida no está vacía.
            if (direccionSeleccionada.isNotEmpty()) {
                tvDireccionSeleccionada.text = direccionSeleccionada
                tvDireccionSeleccionada.setTextColor(Color.BLACK)
            } else {
                tvDireccionSeleccionada.text = "Ubicación seleccionada (sin dirección)"
                tvDireccionSeleccionada.setTextColor(Color.BLACK)
            }
        }
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        if (!modoEdicion) {
            val edad = if (spinnerEdad.selectedItemPosition > 0) spinnerEdad.selectedItem.toString() else ""
            restaurarBarras(etTamanoMascota.text.toString(), edad)
            actualizarMapaPreview()
        }
    }

    // Guardar lista de imágenes antes de destruir la Activity
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putDouble("latitudReporte", latitudSeleccionada)
        outState.putDouble("longitudReporte", longitudSeleccionada)
        outState.putString("direccionReporte", direccionSeleccionada)
        outState.putString("fotoCamaraReporte", fotoPendiente?.toString())
        outState.putString("archivoCamaraReporte", archivoPendiente)
        if (modoEdicion && (reporteCargado || fotosRestauradas)) {
            outState.putStringArrayList("fotosExistentes", ArrayList(fotosExistentes))
        }
        // Guarda dentro del Bundle una copia de la lista de imágenes seleccionadas.
        outState.putParcelableArrayList(
            "imagenesSeleccionadas",
            // Convierte la MutableList<Uri> en un ArrayList<Uri>
            ArrayList(imagenesSeleccionadas)
        )
    }

    // ── Spinner listener ──────────────────────────────────────────────────────
    private val spinnerItemSelectedListener =
        object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                // Referencia al Spinner que generó el evento
                parent: android.widget.AdapterView<*>?,
                view: View?,
                position: Int,
                // Identificador del elemento seleccionado.
                id: Long
            ) {
                (view as? TextView)?.setTextColor(Color.BLACK)
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }

    // ── Imagen principal ──────────────────────────────────────────────────────
    private fun actualizarImagenPrincipal() {
        val primeraFoto: Any? = fotosExistentes.firstOrNull() ?: imagenesSeleccionadas.firstOrNull()
        Glide.with(this).clear(imgPrincipal)
        if (primeraFoto != null) {
            imgPrincipal.scaleType = ImageView.ScaleType.CENTER_CROP
            Glide.with(this).load(primeraFoto).centerCrop().into(imgPrincipal)
        } else {
            imgPrincipal.setImageResource(R.drawable.ic_camera_alt_24)
            imgPrincipal.scaleType = ImageView.ScaleType.CENTER_INSIDE
        }
    }

    // ── Subida a Cloudinary ───────────────────────────────────────────
    private fun subirImagenes(
        uris: List<Uri>,
        usuarioId: String,
        // Recibe una lista con las URLs generadas por Cloudinary.
        onComplete: (List<String>) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        // Comprueba si la lista de imágenes está vacía.
        if (uris.isEmpty()) {
            onComplete(emptyList())
            // Sale de la función.
            return
        }

        // Lista donde se almacenarán las URLs devueltas por Cloudinary.
        val urlsSubidas = MutableList(uris.size) { "" }
        // Contador de imágenes subidas correctamente.
        val contador = java.util.concurrent.atomic.AtomicInteger(0)
        val huboError = java.util.concurrent.atomic.AtomicBoolean(false)

        //Recorre todas las imágenes seleccionadas.
        for ((indice, uri) in uris.withIndex()) {
            MediaManager.get()
                .upload(uri)
                .unsigned("hachiapp")
                .callback(object : UploadCallback {
                    override fun onStart(requestId: String) {}
                    //Se sube el peso y el total que son 500
                    override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}
                    override fun onReschedule(requestId: String, error: ErrorInfo) {}

                    override fun onSuccess(requestId: String, resultData: MutableMap<Any?, Any?>) {
                        if (huboError.get()) return
                        //Se devuele la URL generada
                        val url = resultData["secure_url"]?.toString() ?: ""
                        if (url.isBlank()) {
                            if (huboError.compareAndSet(false, true)) {
                                onFailure(Exception("Cloudinary no devolvió la URL de la imagen"))
                            }
                            return
                        }
                        synchronized(urlsSubidas) {
                            urlsSubidas[indice] = url
                            //Incrementar el contador de imágenes subidas correctamente.
                            if (contador.incrementAndGet() == uris.size) {
                                onComplete(urlsSubidas.toList())
                            }
                        }
                    }

                    override fun onError(requestId: String, error: ErrorInfo) {
                        //Solo se procesa el primer error
                        if (huboError.compareAndSet(false, true)) {
                            //Crea una excepción con la descripción del error
                            onFailure(Exception(error.description ?: "Error desconocido al subir imagen"))
                        }
                    }
                })
                .dispatch(this@ActivityRegistroReporte)
        }
    }

    // ── Miniaturas con botón X para borrar ────────────────────────────────────
    private fun actualizarMiniaturas() {
        val layout = findViewById<LinearLayout>(R.id.layoutMiniaturas)
        // Elimina todas las miniaturas existentes para volver a crearlas.
        layout.removeAllViews()

        //Recorre la lista opteniendo posicion y direccion de imagen
        val fotos = mutableListOf<Any>().apply {
            addAll(fotosExistentes)
            addAll(imagenesSeleccionadas)
        }
        val cantidadExistentes = fotosExistentes.size
        for ((index, foto) in fotos.withIndex()) {
            // Contenedor relativo para imagen + botón X encima
            val contenedor = android.widget.RelativeLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    dpToPx(44), dpToPx(44)
                ).apply { marginEnd = dpToPx(4) }
            }

            // Miniatura
            val imageView = ImageView(this).apply {
                // Tamaño de la imagen.
                layoutParams = android.widget.RelativeLayout.LayoutParams(
                    dpToPx(40), dpToPx(40)
                ).apply {
                    addRule(android.widget.RelativeLayout.ALIGN_PARENT_BOTTOM)
                    addRule(android.widget.RelativeLayout.ALIGN_PARENT_START)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                // Carga la imagen correspondiente.

            }

            Glide.with(this).load(foto).centerCrop().into(imageView)

            // Tap en miniatura → mostrar en imagen principal
            imageView.setOnClickListener {
                Glide.with(this).load(foto).centerCrop().into(imgPrincipal)
                imgPrincipal.scaleType = ImageView.ScaleType.CENTER_CROP
            }

            // Botón X rojo en esquina superior derecha
            val btnEliminar = TextView(this).apply {
                layoutParams = android.widget.RelativeLayout.LayoutParams(
                    dpToPx(16), dpToPx(16)
                ).apply {
                    addRule(android.widget.RelativeLayout.ALIGN_PARENT_TOP)
                    addRule(android.widget.RelativeLayout.ALIGN_PARENT_END)
                }
                text = "✕"
                textSize = 8f
                gravity = android.view.Gravity.CENTER
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#CC0000"))
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(Color.parseColor("#CC0000"))
                }
            }

            btnEliminar.setOnClickListener {
                // Elimina la imagen correspondiente de la lista.
                if (guardando || (modoEdicion && !reporteCargado)) return@setOnClickListener
                if (index < cantidadExistentes) {
                    fotosExistentes.removeAt(index)
                } else {
                    imagenesSeleccionadas.removeAt(index - cantidadExistentes)
                }
                actualizarMiniaturas()
                actualizarImagenPrincipal()
            }

            contenedor.addView(imageView)
            contenedor.addView(btnEliminar)
            layout.addView(contenedor)
        }
    }
    // Convierte una medida en dp (density-independent pixels)
    // a píxeles reales según la densidad de la pantalla.
    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()
}
