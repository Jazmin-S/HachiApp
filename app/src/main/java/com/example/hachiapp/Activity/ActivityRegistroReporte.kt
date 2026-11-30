package com.example.hachiapp.Activity

import android.app.DatePickerDialog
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

    // ── Scroll (fix mapa) ─────────────────────────────────────────────────────
    private lateinit var scrollViewPrincipal: ScrollView

    // ── ImageView principal ───────────────────────────────────────────────────
    private lateinit var imgPrincipal: ImageView

    // ── Seleccionar imágenes (una por una) ────────────────────────────────────
    private val seleccionarImagenes =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@registerForActivityResult //Detiene el codigo inmediatamente

            if (guardando || (modoEdicion && !reporteCargado)) return@registerForActivityResult

            if (fotosExistentes.size + imagenesSeleccionadas.size >= MAX_IMAGENES) {
                Toast.makeText(this, "Máximo $MAX_IMAGENES fotos permitidas", Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }

            try {
                contentResolver.takePersistableUriPermission( //Otorga permisos permanentes
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) { /* ignorar */ }

            imagenesSeleccionadas.add(uri)
            actualizarMiniaturas()
            actualizarImagenPrincipal()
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
        configurarMenu(spinnerEstado, R.array.estados_mascota, "Selecciona el estado")
        configurarBarras()
        spinnerTipoMascota.setOnItemSelectedListener(spinnerItemSelectedListener)
        spinnerEdad.setOnItemSelectedListener(spinnerItemSelectedListener)
        spinnerEstado.setOnItemSelectedListener(spinnerItemSelectedListener)

        // Crea un objeto de la clase ReporteRepository.
        val repository = ReporteRepository()

        // ── Paleta de colores ─────────────────────────────────────────────────
        val colorMap = mapOf(
            R.id.colorNegro to Pair("#1A1A1A", "Negro"),
            R.id.colorGrisOscuro to Pair("#555555", "Gris oscuro"),
            R.id.colorGrisClaro to Pair("#BBBBBB", "Gris claro"),
            R.id.colorBlanco to Pair("#F5F5F5", "Blanco"),
            R.id.colorCafeOscuro to Pair("#4E2A04", "Café oscuro"),
            R.id.colorCafe to Pair("#8B4513", "Café"),
            R.id.colorBeige to Pair("#D2B48C", "Beige"),
            R.id.colorDorado to Pair("#DAA520", "Dorado"),
            R.id.colorNaranja to Pair("#E07020", "Naranja"),
            R.id.colorAmarillo to Pair("#F5D000", "Amarillo"),
            R.id.colorRojo to Pair("#CC2200", "Rojo"),
            R.id.colorRosa to Pair("#F4A0B0", "Rosa"),
            R.id.colorAzul to Pair("#1565C0", "Azul"),
            R.id.colorAzulClaro to Pair("#64B5F6", "Azul claro"),
            R.id.colorVerde to Pair("#2E7D32", "Verde"),
            R.id.colorVerdeClaro to Pair("#A5D6A7", "Verde claro")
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
                Toast.makeText(this, "Máximo $MAX_IMAGENES fotos permitidas. Elimina una para agregar otra.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            seleccionarImagenes.launch(arrayOf("image/*"))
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

            if (nombreMascota.isEmpty() || razaMascota.isEmpty() ||
                colorMascota.isEmpty() || tamano.isEmpty() ||
                descripcion.isEmpty()
            ) {
                Toast.makeText(this, "Complete todos los campos obligatorios", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (spinnerTipoMascota.selectedItemPosition <= 0 ||
                spinnerEdad.selectedItemPosition <= 0 || spinnerEstado.selectedItemPosition <= 0) {
                Toast.makeText(this, "Selecciona el tipo, la edad y el estado de la mascota", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (fechaExtravio.isEmpty() || fechaExtravio == "Fecha" || fechaExtravio == "Fecha *") {
                Toast.makeText(this, "Seleccione la fecha de extravío", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (latitudSeleccionada == 0.0 && longitudSeleccionada == 0.0) {
                Toast.makeText(this, "Seleccione la ubicación en el mapa", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            //// Obtiene el identificador (uid) del usuario actualmente autenticado
            val usuarioId = FirebaseAuth.getInstance().currentUser?.uid ?: run {
                Toast.makeText(this, "Debes iniciar sesión para reportar", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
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
                                            androidx.appcompat.app.AlertDialog.Builder(this)
                                                .setTitle("Reporte actualizado")
                                                .setMessage("Los cambios de tu reporte se guardaron correctamente.")
                                                .setIcon(android.R.drawable.ic_dialog_info)
                                                .setCancelable(false)
                                                .setPositiveButton("Aceptar") { _, _ ->
                                                    setResult(RESULT_OK)
                                                    finish()
                                                }
                                                .show()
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
                                        Toast.makeText(this, "Error al actualizar: ${e.message}", Toast.LENGTH_LONG).show()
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
                            Toast.makeText(this, "Error al subir imágenes: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                )
                return@setOnClickListener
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
                                Toast.makeText(this, "Reporte guardado con éxito", Toast.LENGTH_SHORT).show()
                                btnGuardar.isEnabled = true
                                finish()
                            }
                        },
                        onError = { e ->
                            runOnUiThread {
                                Toast.makeText(this, "Error al guardar: ${e.message}", Toast.LENGTH_SHORT).show()
                                guardando = false
                                btnFoto.isEnabled = true
                                btnGuardar.isEnabled = true
                            }
                        }
                    )
                },
                onFailure = { e ->
                    runOnUiThread {
                        Toast.makeText(this, "Error al subir imágenes: ${e.message}", Toast.LENGTH_SHORT).show()
                        guardando = false
                        btnFoto.isEnabled = true
                        btnGuardar.isEnabled = true
                    }
                }
            )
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
            Toast.makeText(this, "No se pudo identificar el reporte o el usuario", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        FirebaseFirestore.getInstance().collection("reportes")
            .document(reporteId).get()
            .addOnSuccessListener { documento ->
                val reporte = documento.toObject(Reporte::class.java)
                if (reporte == null || reporte.usuarioId != uid) {
                    Toast.makeText(this, "Reporte inexistente o sin permiso de edición", Toast.LENGTH_LONG).show()
                    finish()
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
                Toast.makeText(this, "Error al cargar reporte: ${e.message}", Toast.LENGTH_LONG).show()
                finish()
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
