package com.example.hachiapp.Activity

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.example.hachiapp.R
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import java.io.File

class ActivityVolante : AppCompatActivity(), OnMapReadyCallback {

    private var latitud   = 0.0
    private var longitud  = 0.0
    private var nombre    = ""
    private var reporteId = ""
    private var usuarioId = ""
    // Archivo temporal que se guardará
    private var archivoPendiente: File? = null

    // Evitar descargas simultáneas
    private var preparandoVolante = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_volante)

        savedInstanceState
            ?.getString("archivoVolantePendiente")
            ?.let { nombreArchivo ->

                val archivo = File(cacheDir, nombreArchivo)

                if (archivo.exists()) {

                    archivoPendiente = archivo
                }
            }

        // Leer extras del Intent
        nombre    = intent.getStringExtra("nombreMascota") ?: ""
        latitud   = intent.getDoubleExtra("latitud", 0.0)
        longitud  = intent.getDoubleExtra("longitud", 0.0)
        usuarioId = intent.getStringExtra("usuarioId") ?: ""
        reporteId = intent.getStringExtra("reporteId") ?: ""

        // Mostrar datos del reporte
        findViewById<TextView>(R.id.txtNombre).text =
            obtenerDato("nombreMascota", "Sin nombre")
        findViewById<TextView>(R.id.txtRaza).text = obtenerDato("razaMascota")
        findViewById<TextView>(R.id.txtEdad).text = obtenerDato("edadMascota")
        findViewById<TextView>(R.id.txtTamano).text = obtenerDato("tamano")
        findViewById<TextView>(R.id.txtColor).text = obtenerDato("colorMascota")
        findViewById<TextView>(R.id.txtFecha).text = obtenerDato("fechaExtravio")
        findViewById<TextView>(R.id.TxtDireccion).text =
            obtenerDato("direccion", "Sin dirección registrada")
        findViewById<TextView>(R.id.txtEspecificaciones).text =
            obtenerDato("descripcion", "Sin descripción")
        findViewById<TextView>(R.id.recompensa).text =
            "Recompensa: ${obtenerDato("recompensa", "Sin recompensa")}"

        findViewById<View>(R.id.btnRegresarDetalle).setOnClickListener {
            finish()
        }

        mostrarEstado()

        // Imagen
        val imagenUrl = intent.getStringExtra("imagenUrl")
        val imgMascota = findViewById<ImageView>(R.id.imgMascota)
        if (!imagenUrl.isNullOrEmpty()) {
            Glide.with(this).load(imagenUrl).placeholder(R.drawable.foto).into(imgMascota)
        }

        // Nombre del dueño desde Firestore
        val txtDueno = findViewById<TextView>(R.id.txtDueno)
        if (usuarioId.isNotEmpty()) {
            FirebaseFirestore.getInstance()
                .collection("usuarios")
                .document(usuarioId)
                .get()
                .addOnSuccessListener { doc ->
                    txtDueno.text = doc.getString("nombre") ?: "Desconocido"
                }
        }

        // Botones
        val btnEncontrado = findViewById<LinearLayout>(R.id.btnEncontrado)
        val btnEditar     = findViewById<LinearLayout>(R.id.btnEditar)
        val btnMensajes   = findViewById<LinearLayout>(R.id.btnMensajes)

        val uidActual = FirebaseAuth.getInstance().currentUser?.uid

        if (uidActual != null && uidActual == usuarioId) {
            // Es el dueño → mostrar Encontrado y Editar, ocultar Mensajes
            btnEncontrado.visibility = View.VISIBLE
            btnEditar.visibility     = View.VISIBLE
            btnMensajes.visibility   = View.GONE

            // Encontrado → eliminar el reporte de Firestore
            btnEncontrado.setOnClickListener {
                if (reporteId.isEmpty()) {
                    Toast.makeText(this, "Error: ID del reporte no encontrado", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                FirebaseFirestore.getInstance()
                    .collection("reportes")
                    .document(reporteId)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "¡Qué buena noticia! Reporte eliminado.", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Error al eliminar: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }

            // Editar → abrir ActivityRegistroReporte con datos precargados
            btnEditar.setOnClickListener {
                val intent = Intent(this, ActivityRegistroReporte::class.java)
                intent.putExtra("modoEdicion", true)
                intent.putExtra("reporteId",    reporteId)
                intent.putExtra("nombreMascota", nombre)
                intent.putExtra("razaMascota",   this.intent.getStringExtra("razaMascota") ?: "")
                intent.putExtra("edadMascota",   this.intent.getStringExtra("edadMascota") ?: "")
                intent.putExtra("tamano",        this.intent.getStringExtra("tamano") ?: "")
                intent.putExtra("colorMascota",  this.intent.getStringExtra("colorMascota") ?: "")
                intent.putExtra("descripcion",   this.intent.getStringExtra("descripcion") ?: "")
                intent.putExtra("fechaExtravio", this.intent.getStringExtra("fechaExtravio") ?: "")
                intent.putExtra("estadoMascota", this.intent.getStringExtra("estadoMascota") ?: "")
                intent.putExtra("direccion",     this.intent.getStringExtra("direccion") ?: "")
                intent.putExtra("recompensa",    this.intent.getStringExtra("recompensa") ?: "")
                intent.putExtra("latitud",       latitud)
                intent.putExtra("longitud",      longitud)
                intent.putExtra("imagenUrl",     this.intent.getStringExtra("imagenUrl") ?: "")
                startActivity(intent)
            }

        } else {
            // No es el dueño → ocultar Encontrado y Editar, mostrar Mensajes
            btnEncontrado.visibility = View.GONE
            btnEditar.visibility     = View.GONE
            btnMensajes.visibility   = View.VISIBLE

            // Mensajes → ir a ActivityChat con el usuarioId del dueño
            btnMensajes.setOnClickListener {
                val intent = Intent(this, ActivityChat::class.java)
                intent.putExtra("receptorId",     usuarioId)
                intent.putExtra("nombreMascota",  nombre)
                intent.putExtra("reporteId",      reporteId)
                startActivity(intent)
            }
        }



        // Abrir la vista previa del volante
        findViewById<com.google.android.material.button.MaterialButton>(
            R.id.btnDescargarVolante
        ).setOnClickListener {
            mostrarVistaPreviaVolante()
        }

        // Inicializar Google Maps con las coordenadas del reporte
        if (ubicacionValida()) {
            val mapaDetalle = supportFragmentManager
                .findFragmentById(R.id.mapaDetalle) as SupportMapFragment

            mapaDetalle.getMapAsync(this)
        } else {
            findViewById<View>(R.id.contenedorMapaDetalle).visibility = View.GONE
            findViewById<TextView>(R.id.txtMapaNoDisponible).visibility = View.VISIBLE
        }
    }

    // ================= ESTADO DEL REPORTE =================

    private fun mostrarEstado() {
        val txtEstado = findViewById<TextView>(R.id.txtEstadoDetalle)
        val estado = obtenerDato("estadoMascota", "Sin estado").trim()
        txtEstado.text = estado.replaceFirstChar { it.uppercase() }

        val colorFondo: Int
        val colorTexto: Int

        when (estado.lowercase()) {
            "perdido" -> {
                colorFondo = R.color.hachi_fondo_perdido
                colorTexto = R.color.hachi_estado_perdido
            }
            "visto" -> {
                colorFondo = R.color.hachi_fondo_visto
                colorTexto = R.color.hachi_estado_visto
            }
            "encontrado", "en resguardo" -> {
                colorFondo = R.color.hachi_fondo_encontrado
                colorTexto = R.color.hachi_estado_encontrado
            }
            else -> {
                colorFondo = R.color.hachi_fondo_estado_neutro
                colorTexto = R.color.hachi_texto_secundario
            }
        }

        val fondo = GradientDrawable()
        fondo.setColor(getColor(colorFondo))
        fondo.cornerRadius = 20f * resources.displayMetrics.density
        txtEstado.background = fondo
        txtEstado.setTextColor(getColor(colorTexto))
    }

    // ================= UBICACIÓN DEL REPORTE =================

    private fun ubicacionValida(): Boolean {
        return intent.hasExtra("latitud") && intent.hasExtra("longitud") &&
                latitud in -90.0..90.0 && longitud in -180.0..180.0 &&
                (latitud != 0.0 || longitud != 0.0)
    }

    override fun onMapReady(googleMap: GoogleMap) {
        if (!ubicacionValida()) return

        val ubicacion = LatLng(latitud, longitud)

        googleMap.addMarker(
            MarkerOptions()
                .position(ubicacion)
                .title(nombre.ifBlank { "Mascota" })
                .snippet("Ubicación registrada")
        )

        googleMap.moveCamera(
            CameraUpdateFactory.newLatLngZoom(ubicacion, 16f)
        )

        googleMap.mapType = GoogleMap.MAP_TYPE_NORMAL
        googleMap.uiSettings.isZoomControlsEnabled = true
        googleMap.uiSettings.isZoomGesturesEnabled = true
        googleMap.uiSettings.isCompassEnabled = false
        // Evitar conflictos con el desplazamiento del ScrollView
        googleMap.uiSettings.isScrollGesturesEnabled = false
        googleMap.uiSettings.isRotateGesturesEnabled = false
        googleMap.uiSettings.isTiltGesturesEnabled = false
    }

// ================= CAPTURAR VOLANTE =================

    private fun capturarVolante(contenido: View): Bitmap {

        val ancho = contenido.width

        val alto = contenido.height

        if (ancho <= 0 || alto <= 0) {

            throw IllegalStateException(
                "El volante todavía no está preparado"
            )
        }

        // Aumentar la resolución sin consumir
        // demasiada memoria

        val escala = minOf(
            2f,
            1600f / ancho,
            3200f / alto
        )

        val bitmap = Bitmap.createBitmap(
            (ancho * escala).toInt().coerceAtLeast(1),
            (alto * escala).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)

        canvas.drawColor(Color.WHITE)

        canvas.scale(escala, escala)

        contenido.draw(canvas)

        return bitmap
    }


// ================= GENERAR ARCHIVO PDF =================

    private fun generarPDF(
        bitmap: Bitmap,
        archivo: File
    ) {

        val documento = PdfDocument()

        try {

            // Dimensiones de una página A4

            val anchoPagina = 595

            val altoPagina = 842

            val margen = 24f

            val paginaInfo = PdfDocument.PageInfo.Builder(
                anchoPagina,
                altoPagina,
                1
            ).create()

            val pagina = documento.startPage(paginaInfo)

            val canvas = pagina.canvas

            canvas.drawColor(Color.WHITE)

            // Ajustar el volante al tamaño de la hoja

            val anchoDisponible = anchoPagina - margen * 2

            val altoDisponible = altoPagina - margen * 2

            val escala = minOf(
                anchoDisponible / bitmap.width,
                altoDisponible / bitmap.height
            )

            val anchoFinal = bitmap.width * escala

            val altoFinal = bitmap.height * escala

            // Centrar el volante en la página

            val izquierda = (anchoPagina - anchoFinal) / 2

            val arriba = (altoPagina - altoFinal) / 2

            val destino = RectF(
                izquierda,
                arriba,
                izquierda + anchoFinal,
                arriba + altoFinal
            )

            canvas.drawBitmap(
                bitmap,
                null,
                destino,
                Paint(Paint.FILTER_BITMAP_FLAG)
            )

            documento.finishPage(pagina)

            // Guardar PDF en el archivo temporal

            archivo.outputStream().use { salida ->

                documento.writeTo(salida)
            }

        } finally {

            documento.close()
        }
    }


// ================= PREPARAR DESCARGA =================

    private fun prepararDescargaVolante(
        contenido: View,
        formato: String
    ) {

        if (preparandoVolante || archivoPendiente != null) {

            Toast.makeText(
                this,
                "Ya hay una descarga en proceso",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        val bitmap = try {

            capturarVolante(contenido)

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "No se pudo preparar el volante",
                Toast.LENGTH_SHORT
            ).show()

            return
        }

        preparandoVolante = true

        // Generar el archivo sin bloquear la interfaz

        Thread {

            var archivo: File? = null

            try {

                val archivoTemporal = File.createTempFile(
                    "volante_",
                    ".$formato",
                    cacheDir
                )

                archivo = archivoTemporal

                if (formato == "pdf") {

                    generarPDF(bitmap, archivoTemporal)

                } else {

                    archivoTemporal.outputStream().use { salida ->

                        val guardado = bitmap.compress(
                            Bitmap.CompressFormat.PNG,
                            100,
                            salida
                        )

                        if (!guardado) {

                            throw IllegalStateException(
                                "No se pudo generar el PNG"
                            )
                        }
                    }
                }

                runOnUiThread {

                    preparandoVolante = false

                    if (isFinishing || isDestroyed) {

                        archivoTemporal.delete()

                        return@runOnUiThread
                    }

                    archivoPendiente = archivoTemporal

                    // Nombre del archivo

                    val nombreSeguro = nombre
                        .replace(Regex("[^\\p{L}\\p{N}_-]"), "_")
                        .take(40)
                        .ifBlank { "Mascota" }

                    val nombreArchivo =
                        "HachiApp_${nombreSeguro}.$formato"

                    // Abrir selector de archivos

                    val selector = Intent(
                        Intent.ACTION_CREATE_DOCUMENT
                    )

                    selector.addCategory(
                        Intent.CATEGORY_OPENABLE
                    )

                    selector.type = if (formato == "pdf") {

                        "application/pdf"

                    } else {

                        "image/png"
                    }

                    selector.putExtra(
                        Intent.EXTRA_TITLE,
                        nombreArchivo
                    )

                    try {

                        guardarVolante.launch(selector)

                    } catch (e: Exception) {

                        archivoTemporal.delete()

                        archivoPendiente = null

                        Toast.makeText(
                            this,
                            "No se pudo abrir el selector de archivos",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

            } catch (e: Exception) {

                archivo?.delete()

                runOnUiThread {

                    preparandoVolante = false

                    if (!isDestroyed) {

                        Toast.makeText(
                            this,
                            "Error al generar el volante",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

            } finally {

                bitmap.recycle()
            }

        }.start()
    }


// ================= GUARDAR ARCHIVO =================

    private val guardarVolante = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->

        val archivo = archivoPendiente

        archivoPendiente = null

        val uri = resultado.data?.data

        // El usuario canceló la descarga

        if (resultado.resultCode != Activity.RESULT_OK ||
            uri == null
        ) {

            archivo?.delete()

            return@registerForActivityResult
        }

        if (archivo == null || !archivo.exists()) {

            Toast.makeText(
                this,
                "No se pudo recuperar el volante. Intenta nuevamente.",
                Toast.LENGTH_LONG
            ).show()

            return@registerForActivityResult
        }

        // Copiar el archivo a la ubicación seleccionada

        Thread {

            try {

                val salida = contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException(
                        "No se pudo abrir el archivo"
                    )

                salida.use { stream ->

                    archivo.inputStream().use { entrada ->

                        entrada.copyTo(stream)
                    }
                }

                runOnUiThread {

                    if (!isDestroyed) {

                        Toast.makeText(
                            this,
                            "Volante guardado correctamente",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

            } catch (e: Exception) {

                runOnUiThread {

                    if (!isDestroyed) {

                        Toast.makeText(
                            this,
                            "Error al guardar el volante",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

            } finally {

                // Eliminar archivo temporal

                archivo.delete()
            }

        }.start()
    }



// ================= VISTA PREVIA DEL VOLANTE =================

    private fun mostrarVistaPreviaVolante() {

        val vista = layoutInflater.inflate(
            R.layout.vista_previa_volante,
            null
        )

        val contenido = vista.findViewById<LinearLayout>(
            R.id.contenidoVolante
        )

        val imagen = vista.findViewById<ImageView>(
            R.id.imgMascotaPrevia
        )

        val titulo = vista.findViewById<TextView>(
            R.id.txtTituloPrevia
        )

        val btnPDF = vista.findViewById<Button>(
            R.id.btnDescargarPDF
        )

        val btnPNG = vista.findViewById<Button>(
            R.id.btnDescargarPNG
        )

        val btnCerrar = vista.findViewById<Button>(
            R.id.btnCerrarPrevia
        )

        // Obtener los datos del reporte

        val estado = intent.getStringExtra("estadoMascota")
            ?.trim()?.lowercase().orEmpty()

        val imagenUrl = intent.getStringExtra("imagenUrl")

        val nombreMascota = obtenerDato("nombreMascota")

        val raza = obtenerDato("razaMascota")

        val edad = obtenerDato("edadMascota")

        val tamano = obtenerDato("tamano")

        val color = obtenerDato("colorMascota")

        val descripcion = obtenerDato("descripcion")

        val direccion = obtenerDato("direccion")

        val fecha = obtenerDato("fechaExtravio")

        val recompensa = obtenerDato(
            "recompensa",
            "Sin recompensa"
        )

        // Cambiar encabezado según el estado

        titulo.text = when (estado) {

            "perdido" -> "¡MASCOTA PERDIDA!"

            "visto" -> "¡MASCOTA VISTA!"

            "encontrado", "en resguardo" ->
                "¡MASCOTA ENCONTRADA!"

            else -> "REPORTE DE MASCOTA"
        }

        val colorEstado = when (estado) {

            "perdido" -> "#C62828"

            "visto" -> "#1565C0"

            "encontrado", "en resguardo" -> "#2E7D32"

            else -> "#675443"
        }

        titulo.setBackgroundColor(
            Color.parseColor(colorEstado)
        )

        // Mostrar información de la mascota

        vista.findViewById<TextView>(
            R.id.txtNombrePrevia
        ).text = nombreMascota

        vista.findViewById<TextView>(
            R.id.txtCaracteristicasPrevia
        ).text = "Raza: $raza\n" +
                "Edad: $edad\n" +
                "Tamaño: $tamano\n" +
                "Color: $color"

        vista.findViewById<TextView>(
            R.id.txtDescripcionPrevia
        ).text = descripcion

        vista.findViewById<TextView>(
            R.id.txtUbicacionPrevia
        ).text = direccion

        vista.findViewById<TextView>(
            R.id.txtFechaPrevia
        ).text = "Fecha: $fecha"

        val txtRecompensa = vista.findViewById<TextView>(
            R.id.txtRecompensaPrevia
        )

        txtRecompensa.text = "Recompensa: $recompensa"

        val encontrado = estado == "encontrado" ||
                estado == "en resguardo"

        if (encontrado) {
            txtRecompensa.visibility = View.GONE
        }

        vista.findViewById<TextView>(
            R.id.txtMensajePrevia
        ).text = when (estado) {

            "perdido" -> "¡Ayúdanos a encontrarla!"

            "visto" -> "¿Reconoces a esta mascota?"

            "encontrado", "en resguardo" ->
                "¡Gracias por tu ayuda!"

            else -> "Consulta la información del reporte"
        }

        // Crear ventana de vista previa

        val dialogo = AlertDialog.Builder(this)
            .setView(vista)
            .create()

        // Evitar descargar antes de cargar la fotografía

        btnPDF.isEnabled = false

        btnPNG.isEnabled = false

        val target = object : CustomTarget<Bitmap>(1000, 1000) {

            override fun onResourceReady(
                resource: Bitmap,
                transition: Transition<in Bitmap>?
            ) {

                imagen.setImageBitmap(resource)

                btnPDF.isEnabled = true

                btnPNG.isEnabled = true
            }

            override fun onLoadFailed(
                errorDrawable: Drawable?
            ) {

                imagen.setImageResource(R.drawable.foto)

                btnPDF.isEnabled = true

                btnPNG.isEnabled = true

                Toast.makeText(
                    this@ActivityVolante,
                    "No se pudo cargar la fotografía",
                    Toast.LENGTH_SHORT
                ).show()
            }

            override fun onLoadCleared(
                placeholder: Drawable?
            ) {

                imagen.setImageDrawable(placeholder)
            }
        }

        val gestorImagenes = Glide.with(this)

        if (!imagenUrl.isNullOrBlank()) {

            gestorImagenes
                .asBitmap()
                .load(imagenUrl)
                .fitCenter()
                .into(target)

        } else {

            imagen.setImageResource(R.drawable.foto)

            btnPDF.isEnabled = true

            btnPNG.isEnabled = true
        }

        // Descargar archivo PDF

        btnPDF.setOnClickListener {

            prepararDescargaVolante(contenido, "pdf")
        }

        // Descargar archivo PNG

        btnPNG.setOnClickListener {

            prepararDescargaVolante(contenido, "png")
        }

        // Cerrar vista previa

        btnCerrar.setOnClickListener {

            dialogo.dismiss()
        }

        dialogo.setOnDismissListener {

            gestorImagenes.clear(target)
        }

        dialogo.show()

        // Tamaño de la ventana

        dialogo.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.94f).toInt(),
            (resources.displayMetrics.heightPixels * 0.85f).toInt()
        )
    }
    // Obtener información evitando campos vacíos

    private fun obtenerDato(
        clave: String,
        valorDefecto: String = "No especificado"
    ): String {

        return intent.getStringExtra(clave)
            ?.takeIf { it.isNotBlank() }
            ?: valorDefecto
    }
    override fun onSaveInstanceState(outState: Bundle) {

        outState.putString(
            "archivoVolantePendiente",
            archivoPendiente?.name
        )

        super.onSaveInstanceState(outState)
    }
}