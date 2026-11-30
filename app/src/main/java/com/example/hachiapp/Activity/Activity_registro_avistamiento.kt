package com.example.hachiapp.Activity

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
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

                imagenSeleccionada = uri

                imgAvistamiento.setImageURI(uri)
            }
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

        // ================= RECIBIR MASCOTA =================

        reporteId =
            intent.getStringExtra("reporteId") ?: ""

        nombreMascota =
            intent.getStringExtra("nombreMascota") ?: ""

        // Comprobar que exista un reporte asociado

        if (reporteId.isBlank()) {

            btnPublicar.isEnabled = false

            AlertDialog.Builder(this)
                .setTitle("Selecciona una mascota")
                .setMessage(
                    "Debes seleccionar una mascota reportada antes de registrar un avistamiento."
                )
                .setCancelable(false)
                .setPositiveButton("Aceptar") { _, _ ->

                    finish()
                }
                .show()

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

                AlertDialog.Builder(this)
                    .setTitle("Error de conexión")
                    .setMessage(
                        "No se pudo verificar el reporte de la mascota."
                    )
                    .setCancelable(false)
                    .setPositiveButton("Reintentar") { _, _ ->

                        verificarReporte()
                    }
                    .setNegativeButton("Cancelar") { _, _ ->

                        finish()
                    }
                    .show()
            }
    }

    private fun mostrarErrorReporte(mensaje: String) {

        btnPublicar.isEnabled = false

        AlertDialog.Builder(this)
            .setTitle("Reporte no disponible")
            .setMessage(mensaje)
            .setCancelable(false)
            .setPositiveButton("Aceptar") { _, _ ->

                finish()
            }
            .show()
    }

    // ================= EVENTOS =================

    private fun setupListeners() {

        // Seleccionar fotografía

        imgAvistamiento.setOnClickListener {

            seleccionarImagen.launch(
                arrayOf("image/*")
            )
        }

        // Seleccionar ubicación

        cardMapa.setOnClickListener {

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

            mostrarMensaje(
                "Sesión requerida",
                "Debes iniciar sesión para registrar un avistamiento."
            )

            return
        }

        // Validar reporte asociado

        if (reporteId.isBlank()) {

            mostrarMensaje(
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

            return
        }

        // Validar ubicación

        if (!ubicacionSeleccionada) {

            mostrarMensaje(
                "Ubicación requerida",
                "Selecciona en el mapa el lugar donde viste a la mascota."
            )

            return
        }

        // Confirmar publicación

        AlertDialog.Builder(this)
            .setTitle("Confirmar avistamiento")
            .setMessage(
                "¿Deseas publicar el avistamiento de $nombreMascota?"
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Publicar") { _, _ ->

                publicarAvistamiento(
                    usuarioId,
                    descripcion
                )
            }
            .show()
    }

    // ================= PUBLICAR AVISTAMIENTO =================

    private fun publicarAvistamiento(
        usuarioId: String,
        descripcion: String
    ) {

        btnPublicar.isEnabled = false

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
                            error.description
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

                        AlertDialog.Builder(
                            this@Activity_registro_avistamiento
                        )
                            .setTitle("¡Avistamiento publicado!")
                            .setMessage(
                                "El avistamiento de $nombreMascota se registró correctamente. Gracias por ayudar a encontrar mascotas."
                            )
                            .setCancelable(false)
                            .setPositiveButton("Aceptar") { _, _ ->

                                finish()
                            }
                            .show()
                    }
                }
            },

            onError = { e ->

                runOnUiThread {

                    if (!isFinishing && !isDestroyed) {

                        restaurarBoton()

                        mostrarMensaje(
                            "Error al publicar",
                            e.message ?: "Intenta nuevamente."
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

        AlertDialog.Builder(this)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setPositiveButton("Aceptar", null)
            .show()
    }
}
