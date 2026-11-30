package com.example.hachiapp.Activity

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.example.hachiapp.BD.CloudinaryManager
import com.example.hachiapp.BD.UsuarioRepository
import com.example.hachiapp.R
import com.example.hachiapp.models.Usuario
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import de.hdodenhof.circleimageview.CircleImageView

class ActivityPerfil : AppCompatActivity() {

    private val repository = UsuarioRepository()
    private var perfilCargado = false
    private var guardando = false

    // Imagen seleccionada desde galería
    private var imagenSeleccionada: Uri? = null

    // URL final subida a Cloudinary
    private var urlImagenCloudinary: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_perfil)

        // Inicializa configuración de Cloudinary
        CloudinaryManager.init(this)

        configurarSpinner()
        configurarSeleccionImagen()
        cargarPerfil()
        configurarBotonGuardar()
        configurarBotonCerrarSesion()
    }

    // ================= CERRAR SESIÓN =================
    private fun configurarBotonCerrarSesion() {

        findViewById<MaterialButton>(R.id.btnCerrarSesion).setOnClickListener {

            if (guardando) return@setOnClickListener
            DialogosHachi.confirmar(
                this, "Cerrar sesión",
                "¿Estás seguro de que quieres cerrar sesión?", "Cerrar sesión"
            ) {
                FirebaseAuth.getInstance().signOut()
                val intent = Intent(this, Activity_Login::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }
        }
    }

    // ================= SPINNER EDAD =================
    private fun configurarSpinner() {

        val edades = (1..100).map { it.toString() }

        // Adapter personalizado para controlar colores del dropdown
        val adapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_item,
            edades
        ) {

            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent)
                (view as TextView).setTextColor(Color.BLACK)
                return view
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getDropDownView(position, convertView, parent)
                (view as TextView).setTextColor(Color.BLACK)
                view.setBackgroundColor(Color.WHITE)
                return view
            }
        }

        findViewById<Spinner>(R.id.spinnerEdad).adapter = adapter
    }

    // ================= SELECCIÓN DE IMAGEN =================
    private fun configurarSeleccionImagen() {

        val seleccionarImagen = registerForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->

            if (uri != null && !guardando && perfilCargado) {

                imagenSeleccionada = uri

                // Preview inmediato de imagen seleccionada
                findViewById<CircleImageView>(R.id.imgPerfil).setImageURI(uri)
            }
        }

        findViewById<CircleImageView>(R.id.imgPerfil).setOnClickListener {
            if (!guardando && perfilCargado) seleccionarImagen.launch("image/*")
        }
    }

    // ================= CARGAR PERFIL DESDE FIRESTORE =================
    private fun cargarPerfil() {

        perfilCargado = false
        findViewById<MaterialButton>(R.id.btnGuardarPerfil).isEnabled = false
        if (FirebaseAuth.getInstance().currentUser == null) {
            DialogosHachi.advertencia(this, "Sesión requerida", "Inicia sesión para consultar tu perfil.")
            return
        }
        repository.obtenerPerfil(
            onSuccess = { usuario ->
                if (isFinishing || isDestroyed) return@obtenerPerfil

                findViewById<EditText>(R.id.editNombre).setText(usuario.nombre)
                findViewById<EditText>(R.id.editDescripcion).setText(usuario.descripcion)

                val spinner = findViewById<Spinner>(R.id.spinnerEdad)

                val index = (1..100).indexOfFirst {
                    it.toString() == usuario.edad
                }

                if (index >= 0) spinner.setSelection(index)

                // Carga imagen desde URL si existe
                if (
                    usuario.fotoPerfil.isNotEmpty() &&
                    usuario.fotoPerfil.startsWith("http")
                ) {

                    com.bumptech.glide.Glide.with(this)
                        .load(usuario.fotoPerfil)
                        .placeholder(R.drawable.perfil)
                        .into(findViewById(R.id.imgPerfil))

                    urlImagenCloudinary = usuario.fotoPerfil
                }
                perfilCargado = true
                findViewById<MaterialButton>(R.id.btnGuardarPerfil).isEnabled = true
            },
            onError = {
                DialogosHachi.error(this, "Error al cargar el perfil",
                    "No se pudo recuperar tu información. Regresa a la pantalla anterior e intenta nuevamente.")
            }
        )
    }

    // ================= GUARDAR PERFIL =================
    private fun configurarBotonGuardar() {

        findViewById<MaterialButton>(R.id.btnGuardarPerfil)
            .setOnClickListener {

                if (guardando || !perfilCargado) return@setOnClickListener
                val usuarioActual = FirebaseAuth.getInstance().currentUser
                if (usuarioActual == null) {
                    DialogosHachi.advertencia(this, "Sesión requerida", "Inicia sesión antes de guardar tu perfil.")
                    return@setOnClickListener
                }
                val campoNombre = findViewById<EditText>(R.id.editNombre)
                val nombre = campoNombre.text.toString().trim()
                val descripcion = findViewById<EditText>(R.id.editDescripcion).text.toString().trim()
                val edad = findViewById<Spinner>(R.id.spinnerEdad).selectedItem?.toString().orEmpty()
                val correo = usuarioActual.email.orEmpty()
                if (nombre.isBlank()) {
                    campoNombre.error = "Escribe tu nombre"
                    DialogosHachi.advertencia(this, "Nombre requerido", "Escribe tu nombre antes de guardar los cambios.") {
                        campoNombre.requestFocus()
                    }
                    return@setOnClickListener
                }
                if ((edad.toIntOrNull() ?: 0) !in 1..100) {
                    DialogosHachi.advertencia(this, "Edad requerida", "Selecciona una edad válida.")
                    return@setOnClickListener
                }
                DialogosHachi.confirmar(this, "Guardar cambios",
                    "¿Deseas guardar las modificaciones de tu perfil?", "Guardar") {
                    if (!guardando && FirebaseAuth.getInstance().currentUser?.uid == usuarioActual.uid) {
                        mostrarCarga(true)
                        val imagen = imagenSeleccionada
                        if (imagen != null) {
                            subirImagenYGuardar(imagen, nombre, correo, edad, descripcion)
                        } else {
                            guardarEnFirestore(nombre, correo, edad, descripcion, urlImagenCloudinary)
                        }
                    } else if (!guardando) {
                        DialogosHachi.advertencia(this, "Sesión requerida", "Vuelve a iniciar sesión antes de guardar.")
                    }
                }
            }
    }

    // ================= CLOUDINARY UPLOAD =================
    private fun subirImagenYGuardar(
        uri: Uri,
        nombre: String,
        correo: String,
        edad: String,
        descripcion: String
    ) {

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: run {
            mostrarCarga(false)
            DialogosHachi.advertencia(this, "Sesión requerida", "Inicia sesión para subir tu fotografía.")
            return
        }

        MediaManager.get()
            .upload(uri)
            .unsigned("hachiapp")
            .option("folder", "hachi_perfiles")
            .option("public_id", "perfil_$uid")
            .callback(object : UploadCallback {

                override fun onStart(requestId: String) {}

                override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}

                override fun onReschedule(requestId: String, error: ErrorInfo) {}

                override fun onSuccess(
                    requestId: String,
                    resultData: MutableMap<Any?, Any?>
                ) {

                    val url =
                        resultData["secure_url"]?.toString() ?: ""

                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        if (url.isBlank()) {
                            mostrarCarga(false)
                            DialogosHachi.error(this@ActivityPerfil, "Error de fotografía", "No se obtuvo la imagen subida. Intenta nuevamente.")
                            return@runOnUiThread
                        }
                        if (FirebaseAuth.getInstance().currentUser?.uid != uid) {
                            mostrarCarga(false)
                            DialogosHachi.advertencia(this@ActivityPerfil, "Sesión requerida", "Tu sesión cambió. Vuelve a iniciar sesión.")
                            return@runOnUiThread
                        }
                        guardarEnFirestore(nombre, correo, edad, descripcion, url)
                    }
                }

                override fun onError(requestId: String, error: ErrorInfo) {

                    runOnUiThread {
                        mostrarCarga(false)
                        DialogosHachi.error(this@ActivityPerfil, "Error al subir fotografía",
                            "No se pudo subir tu fotografía. Verifica tu conexión e intenta nuevamente.")
                    }
                }
            })
            .dispatch()
    }

    // ================= FIRESTORE SAVE =================
    private fun guardarEnFirestore(
        nombre: String,
        correo: String,
        edad: String,
        descripcion: String,
        fotoUrl: String
    ) {

        val usuario = Usuario(
            nombre = nombre,
            correo = correo,
            edad = edad,
            descripcion = descripcion,
            fotoPerfil = fotoUrl,
            fechaRegistro = System.currentTimeMillis()
        )

        repository.guardarPerfil(
            usuario = usuario,
            onSuccess = {

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    urlImagenCloudinary = fotoUrl
                    imagenSeleccionada = null
                    mostrarCarga(false)
                    DialogosHachi.exito(this, "¡Perfil actualizado!", "Los cambios de tu perfil se guardaron correctamente.")
                }
            },
            onError = { _ ->

                runOnUiThread {
                    mostrarCarga(false)
                    DialogosHachi.error(this, "Error al guardar el perfil", "No se pudieron guardar tus cambios. Verifica tu conexión e intenta nuevamente.")
                }
            }
        )
    }

    // ================= UI LOADING =================
    private fun mostrarCarga(mostrar: Boolean) {

        runOnUiThread {

            if (isFinishing || isDestroyed) return@runOnUiThread
            guardando = mostrar
            findViewById<MaterialButton>(R.id.btnCerrarSesion).isEnabled = !mostrar
            findViewById<CircleImageView>(R.id.imgPerfil).isEnabled = !mostrar
            findViewById<EditText>(R.id.editNombre).isEnabled = !mostrar
            findViewById<EditText>(R.id.editDescripcion).isEnabled = !mostrar
            findViewById<Spinner>(R.id.spinnerEdad).isEnabled = !mostrar
            val btn = findViewById<MaterialButton>(R.id.btnGuardarPerfil)
            val progress = findViewById<ProgressBar>(R.id.progressBar)

            btn.isEnabled = !mostrar && perfilCargado
            btn.text = if (mostrar) "Guardando..." else "Guardar cambios"
            progress.visibility = if (mostrar) View.VISIBLE else View.GONE
        }
    }
}