package com.example.hachiapp.Activity

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.example.hachiapp.BD.CloudinaryManager
import com.example.hachiapp.BD.ReporteRepository
import com.example.hachiapp.R
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class Activity_registro_avistamiento : AppCompatActivity() {

    private val MAPS_REQUEST_CODE = 600

    // Datos de ubicación

    private var latitud = 0.0
    private var longitud = 0.0
    private var direccion = ""

    private var ubicacionSeleccionada = false

    // Datos de la mascota seleccionada

    private var reporteId = ""
    private var nombreMascota = ""

    // Fotografía del avistamiento

    private var imagenSeleccionada: Uri? = null
    private var fotoPendiente: Uri? = null
    private var archivoPendiente: String? = null
    private var publicando = false

    // Componentes de la interfaz

    private lateinit var btnPerfil: ImageButton
    private lateinit var imgAvistamiento: ImageView
    private lateinit var etDescripcion: EditText
    private lateinit var cardMapa: CardView
    private lateinit var tvDireccion: TextView
    private lateinit var btnPublicar: Button

    // Repositorio

    private val repository = ReporteRepository()

    // ================= SELECCIONAR IMAGEN =================

    private val seleccionarImagen =
        registerForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->

            if (uri != null) {

                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) { }
                imagenSeleccionada = uri
                mostrarFotoSeleccionada()
            }
        }

    private val tomarFoto = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { exito ->
        val uri = fotoPendiente
        val archivo = archivoPendiente?.let { File(it) }
        if (exito && uri != null && archivo != null && archivo.length() > 0) {
            imagenSeleccionada = uri
            mostrarFotoSeleccionada()
        } else {
            archivo?.delete()
            if (exito) {
                DialogosHachi.error(this, "Fotografía no disponible",
                    "No se pudo recuperar la fotografía. Intenta nuevamente.")
            }
        }
        fotoPendiente = null
        archivoPendiente = null
    }

    private val permisoCamara = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) abrirCamara()
        else DialogosHachi.advertencia(this, "Permiso de cámara",
            "Autoriza el acceso a la cámara o selecciona una imagen de la galería.")
    }

    private fun mostrarFotoSeleccionada() {
        Glide.with(this).load(imagenSeleccionada).centerCrop()
            .error(R.drawable.ic_camera_alt_24).into(imgAvistamiento)
    }

    private fun solicitarCamara() {
        // Si el manifiesto declara CAMERA, Android exige concederlo.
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
        if (publicando) return
        try {
            val carpeta = File(cacheDir, "avistamientos")
            if (!carpeta.exists() && !carpeta.mkdirs()) {
                throw java.io.IOException("No se pudo crear la carpeta")
            }
            val archivo = File.createTempFile("avistamiento_", ".jpg", carpeta)
            archivoPendiente = archivo.absolutePath
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", archivo)
            fotoPendiente = uri
            tomarFoto.launch(uri)
        } catch (_: Exception) {
            archivoPendiente?.let { File(it).delete() }
            archivoPendiente = null
            fotoPendiente = null
            DialogosHachi.error(this, "No se pudo abrir la cámara",
                "Comprueba que el dispositivo tenga una aplicación de cámara disponible o elige una imagen de la galería.")
        }
    }

    private fun mostrarOpcionesFoto() {
        if (publicando) return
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
            seleccionarImagen.launch(arrayOf("image/*"))
        }
        vista.findViewById<Button>(R.id.btnCancelarFoto).setOnClickListener {
            dialogo.dismiss()
        }
        dialogo.show()
        dialogo.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("imagenAvistamiento", imagenSeleccionada?.toString())
        outState.putString("fotoPendiente", fotoPendiente?.toString())
        outState.putString("archivoPendiente", archivoPendiente)
        outState.putDouble("latitudAvistamiento", latitud)
        outState.putDouble("longitudAvistamiento", longitud)
        outState.putString("direccionAvistamiento", direccion)
        outState.putBoolean("ubicacionAvistamiento", ubicacionSeleccionada)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContentView(R.layout.activity_registro_avistamiento)

        CloudinaryManager.init(this)

        // Ajustar barras del sistema

        ViewCompat.setOnApplyWindowInsetsListener(
            findViewById(R.id.main)
        ) { v, insets ->

            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
            )

            v.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                systemBars.bottom
            )

            insets
        }

        initViews()

        savedInstanceState?.let { estado ->
            imagenSeleccionada = estado.getString("imagenAvistamiento")?.let { Uri.parse(it) }
            fotoPendiente = estado.getString("fotoPendiente")?.let { Uri.parse(it) }
            archivoPendiente = estado.getString("archivoPendiente")
            latitud = estado.getDouble("latitudAvistamiento")
            longitud = estado.getDouble("longitudAvistamiento")
            direccion = estado.getString("direccionAvistamiento").orEmpty()
            ubicacionSeleccionada = estado.getBoolean("ubicacionAvistamiento")
            if (imagenSeleccionada != null) mostrarFotoSeleccionada()
            if (ubicacionSeleccionada) {
                tvDireccion.text = direccion.ifBlank { "Ubicación seleccionada" }
                tvDireccion.setTextColor(Color.BLACK)
            }
        }

        // ================= RECIBIR MASCOTA =================

        reporteId =
            intent.getStringExtra("reporteId") ?: ""

        nombreMascota =
            intent.getStringExtra("nombreMascota") ?: ""

        // Comprobar que exista un reporte asociado

        if (reporteId.isBlank()) {

            btnPublicar.isEnabled = false

            DialogosHachi.advertencia(
                this,
                "Selecciona una mascota",
                "Debes seleccionar una mascota reportada antes de registrar un avistamiento."
            ) { finish() }

            return
        }

        setupListeners()

        cargarFotoPerfil()

        verificarReporte()
    }

    // ================= INICIALIZAR VISTAS =================

    private fun initViews() {

        btnPerfil =
            findViewById(R.id.BtnPerfil)

        imgAvistamiento =
            findViewById(R.id.imgAvistamiento)

        etDescripcion =
            findViewById(R.id.etDescripcionAvistamiento)

        cardMapa =
            findViewById(R.id.cardMapaAvistamiento)

        tvDireccion =
            findViewById(R.id.tvDireccionAvistamiento)

        btnPublicar =
            findViewById(R.id.btnEnviarAvistamiento)
    }

    // ================= VERIFICAR REPORTE =================

    private fun verificarReporte() {

        btnPublicar.isEnabled = false

        FirebaseFirestore.getInstance()
            .collection("reportes")
            .document(reporteId)
            .get()
            .addOnSuccessListener { documento ->

                if (isFinishing || isDestroyed) {
                    return@addOnSuccessListener
                }

                if (!documento.exists()) {

                    mostrarErrorReporte(
                        "El reporte seleccionado ya no está disponible."
                    )

                    return@addOnSuccessListener
                }

                val estado = documento
                    .getString("estadoMascota")
                    ?.trim()
                    ?.lowercase() ?: ""

                if (estado != "perdido" &&
                    estado != "visto"
                ) {

                    mostrarErrorReporte(
                        "Esta mascota ya no admite nuevos avistamientos."
                    )

                    return@addOnSuccessListener
                }

                // Obtener el nombre directamente de Firebase

                nombreMascota = documento
                    .getString("nombreMascota")
                    .orEmpty()
                    .ifBlank { "Mascota sin nombre" }

                etDescripcion.hint =
                    "Describe dónde y cómo viste a $nombreMascota"

                btnPublicar.isEnabled = true
            }
            .addOnFailureListener {

                if (isFinishing || isDestroyed) {
                    return@addOnFailureListener
                }

                DialogosHachi.error(
                    this,
                    "Error de conexión",
                    "No se pudo verificar el reporte de la mascota. Regresa e intenta nuevamente."
                ) { finish() }
            }
    }

    private fun mostrarErrorReporte(mensaje: String) {

        btnPublicar.isEnabled = false

        DialogosHachi.advertencia(
            this,
            "Reporte no disponible",
            mensaje
        ) { finish() }
    }

    // ================= EVENTOS =================

    private fun setupListeners() {

        // Seleccionar fotografía

        imgAvistamiento.setOnClickListener {

            mostrarOpcionesFoto()
        }

        // Seleccionar ubicación

        cardMapa.setOnClickListener {
            if (publicando) return@setOnClickListener

            val intent = Intent(
                this,
                SeleccionarUbicacionActivity::class.java
            )

            intent.putExtra("latitud", latitud)

            intent.putExtra("longitud", longitud)

            startActivityForResult(
                intent,
                MAPS_REQUEST_CODE
            )
        }

        // Publicar avistamiento

        btnPublicar.setOnClickListener {

            validarYPublicarAvistamiento()
        }

        // Acceso al perfil

        btnPerfil.setOnClickListener {
            if (publicando) return@setOnClickListener

            startActivity(
                Intent(this, ActivityPerfil::class.java)
            )
        }
    }

    // ================= RECIBIR UBICACIÓN =================

    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {

        super.onActivityResult(
            requestCode,
            resultCode,
            data
        )

        if (requestCode == MAPS_REQUEST_CODE &&
            resultCode == RESULT_OK &&
            data != null
        ) {

            if (!data.hasExtra("latitud") ||
                !data.hasExtra("longitud")
            ) {
                return
            }

            latitud =
                data.getDoubleExtra("latitud", 0.0)

            longitud =
                data.getDoubleExtra("longitud", 0.0)

            direccion =
                data.getStringExtra("direccion") ?: ""

            ubicacionSeleccionada =
                latitud in -90.0..90.0 &&
                        longitud in -180.0..180.0

            tvDireccion.text =
                if (direccion.isNotBlank()) {

                    direccion

                } else {

                    "Ubicación seleccionada"
                }

            tvDireccion.setTextColor(Color.BLACK)
        }
    }

    // ================= VALIDACIONES =================

    private fun validarYPublicarAvistamiento() {

        val descripcion =
            etDescripcion.text.toString().trim()

        val usuarioId =
            FirebaseAuth.getInstance().currentUser?.uid

        // Validar sesión

        if (usuarioId.isNullOrBlank()) {

            DialogosHachi.advertencia(
                this,
                "Sesión requerida",
                "Debes iniciar sesión para registrar un avistamiento."
            )

            return
        }

        // Validar reporte asociado

        if (reporteId.isBlank()) {

            DialogosHachi.advertencia(
                this,
                "Mascota no seleccionada",
                "Selecciona una mascota antes de continuar."
            )

            return
        }

        // Validar descripción

        if (descripcion.isBlank()) {

            etDescripcion.error =
                "Agrega una descripción del avistamiento"

            etDescripcion.requestFocus()

            DialogosHachi.advertencia(
                this,
                "Descripción requerida",
                "Describe dónde y cómo viste a la mascota."
            )

            return
        }

        // Validar ubicación

        if (!ubicacionSeleccionada) {

            DialogosHachi.advertencia(
                this,
                "Ubicación requerida",
                "Selecciona en el mapa el lugar donde viste a la mascota."
            )

            return
        }

        // Confirmar publicación

        DialogosHachi.confirmar(
            this,
            "Confirmar avistamiento",
            "¿Deseas publicar el avistamiento de $nombreMascota?",
            "Publicar"
        ) {
            publicarAvistamiento(usuarioId, descripcion)
        }
    }

    // ================= PUBLICAR AVISTAMIENTO =================

    private fun publicarAvistamiento(
        usuarioId: String,
        descripcion: String
    ) {

        if (publicando) return
        publicando = true
        btnPublicar.isEnabled = false
        imgAvistamiento.isEnabled = false
        etDescripcion.isEnabled = false
        btnPublicar.text = "Publicando..."

        // Comprobar nuevamente el estado del reporte

        FirebaseFirestore.getInstance()
            .collection("reportes")
            .document(reporteId)
            .get()
            .addOnSuccessListener { documento ->

                if (isFinishing || isDestroyed) {
                    return@addOnSuccessListener
                }

                val estado = documento
                    .getString("estadoMascota")
                    ?.trim()
                    ?.lowercase()

                if (!documento.exists() ||
                    (estado != "perdido" && estado != "visto")
                ) {

                    mostrarErrorReporte(
                        "El reporte ya no admite avistamientos."
                    )

                    return@addOnSuccessListener
                }

                // Subir imagen si el usuario seleccionó una

                if (imagenSeleccionada != null) {

                    subirImagenYGuardar(
                        usuarioId,
                        descripcion
                    )

                } else {

                    guardarEnFirebase(
                        usuarioId,
                        nombreMascota,
                        descripcion,
                        ""
                    )
                }
            }
            .addOnFailureListener {

                if (!isFinishing && !isDestroyed) {

                    restaurarBoton()

                    mostrarMensaje(
                        "Error de conexión",
                        "No se pudo verificar el reporte. Intenta nuevamente."
                    )
                }
            }
    }

    // ================= CLOUDINARY =================

    private fun subirImagenYGuardar(
        uid: String,
        descripcion: String
    ) {

        val imagen = imagenSeleccionada

        if (imagen == null) {

            guardarEnFirebase(
                uid,
                nombreMascota,
                descripcion,
                ""
            )

            return
        }

        val publicId =
            "avistamiento_${System.currentTimeMillis()}"

        MediaManager.get()
            .upload(imagen)
            .unsigned("hachiapp")
            .option("folder", "hachi_avistamientos")
            .option("public_id", publicId)
            .callback(object : UploadCallback {

                override fun onStart(
                    requestId: String
                ) {}

                override fun onProgress(
                    requestId: String,
                    bytes: Long,
                    totalBytes: Long
                ) {}

                override fun onReschedule(
                    requestId: String,
                    error: ErrorInfo
                ) {}

                override fun onSuccess(
                    requestId: String,
                    resultData: MutableMap<Any?, Any?>
                ) {

                    val url = resultData["secure_url"]
                        ?.toString()
                        .orEmpty()

                    if (url.isBlank()) {

                        runOnUiThread {

                            restaurarBoton()

                            mostrarMensaje(
                                "Error de imagen",
                                "No se pudo obtener la URL de la fotografía."
                            )
                        }

                        return
                    }

                    guardarEnFirebase(
                        uid,
                        nombreMascota,
                        descripcion,
                        url
                    )
                }

                override fun onError(
                    requestId: String,
                    error: ErrorInfo
                ) {

                    runOnUiThread {

                        restaurarBoton()

                        mostrarMensaje(
                            "Error al subir fotografía",
                            "No se pudo subir la fotografía. Intenta nuevamente."
                        )
                    }
                }
            })
            .dispatch()
    }

    // ================= GUARDAR EN FIREBASE =================

    private fun guardarEnFirebase(
        uid: String,
        tipo: String,
        desc: String,
        urlFoto: String
    ) {

        val avistamientoMap = hashMapOf<String, Any>(

            "reporteId" to reporteId,
            "usuarioId" to uid,
            "tipoMascota" to tipo,
            "descripcion" to desc,
            "latitud" to latitud,
            "longitud" to longitud,
            "direccion" to direccion,
            "imagenUrl" to urlFoto,
            "fechaAvistamiento" to Timestamp.now()
        )

        repository.guardarAvistamiento(

            avistamientoMap,

            onSuccess = {

                runOnUiThread {

                    if (!isFinishing && !isDestroyed) {

                        DialogosHachi.exito(
                            this@Activity_registro_avistamiento,
                            "¡Avistamiento publicado!",
                            "El avistamiento de $nombreMascota se registró correctamente. Gracias por ayudar a encontrar mascotas."
                        ) { finish() }
                    }
                }
            },

            onError = { e ->

                runOnUiThread {

                    if (!isFinishing && !isDestroyed) {

                        restaurarBoton()

                        mostrarMensaje(
                            "Error al publicar",
                            "No se pudo guardar el avistamiento. Intenta nuevamente."
                        )
                    }
                }
            }
        )
    }

    // ================= FOTO DE PERFIL =================

    private fun cargarFotoPerfil() {

        val usuario =
            FirebaseAuth.getInstance().currentUser

        if (usuario != null) {

            FirebaseFirestore.getInstance()
                .collection("usuarios")
                .document(usuario.uid)
                .get()
                .addOnSuccessListener { doc ->

                    if (isFinishing || isDestroyed) {
                        return@addOnSuccessListener
                    }

                    val fotoPerfil =
                        doc.getString("fotoPerfil")

                    if (!fotoPerfil.isNullOrBlank()) {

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

    // ================= RESTAURAR BOTÓN =================

    private fun restaurarBoton() {

        publicando = false
        imgAvistamiento.isEnabled = true
        etDescripcion.isEnabled = true
        btnPublicar.isEnabled = true

        btnPublicar.text = "Publicar avistamiento"
    }

    // ================= MOSTRAR MENSAJES =================

    private fun mostrarMensaje(
        titulo: String,
        mensaje: String
    ) {

        if (isFinishing || isDestroyed) {
            return
        }

        DialogosHachi.error(this, titulo, mensaje)
    }
}
