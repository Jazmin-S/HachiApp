package com.example.hachiapp.Activity

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.ImageButton
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.example.hachiapp.R
import com.example.hachiapp.adapters.ReporteInfoWindowAdapter
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import android.widget.Toast
import com.google.android.gms.maps.model.Marker
import android.util.Log
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.LruCache
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.google.android.gms.maps.model.BitmapDescriptor

class ActivityMapa : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap

    // Constante para permiso de ubicación
    private val LOCATION_PERMISSION_REQUEST = 1

    // Zoom mínimo para mostrar fotografías
    private val ZOOM_MOSTRAR_FOTOS = 15f

    // Gestor de imágenes
    private val glideMarcadores by lazy {
        Glide.with(this)
    }

    // Marcadores que actualmente muestran fotografías
    private val fotosAplicadas = mutableSetOf<Marker>()

    // Solicitudes de fotografías
    private val cargasFotos =
        mutableMapOf<Marker, CustomTarget<Bitmap>>()

    // Caché de iconos: máximo 64 miniaturas
    private val cacheIconos =
        LruCache<String, BitmapDescriptor>(64)

    // Firestore (base de datos principal del proyecto)
    private val db = FirebaseFirestore.getInstance()
    // Marcadores del mapa
    private val marcadoresReportes = mutableListOf<Marker>()
    private val marcadoresAvistamientos = mutableListOf<Marker>()

    // Identificador de la consulta actual
    private var cargaMapaId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_mapa)

        // ================= MENÚ INFERIOR =================
        MenuInferior.configurar(this, "mapa")

        // ================= MAPA =================

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.mapa) as SupportMapFragment

        mapFragment.getMapAsync(this)
    }
    // ================= ACTUALIZAR MAPA =================

        override fun onResume() {
            super.onResume()

            if (::mMap.isInitialized) {
                recargarPublicacionesMapa()
            }
        }
    // ================= RECARGAR MAPA =================

    private fun recargarPublicacionesMapa() {

        if (!::mMap.isInitialized) return

        cargaMapaId++

        cargarReportesEnMapa(cargaMapaId)
        cargarAvistamientosEnMapa(cargaMapaId)
    }



// ================= CREAR MARCADOR CON FOTO =================

    private fun crearIconoConFoto(
        foto: Bitmap,
        colorBorde: Int,
        tamano: Int
    ): BitmapDescriptor {

        val bitmap = Bitmap.createBitmap(
            tamano,
            tamano,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)

        val paint = Paint(
            Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
        )

        val centro = tamano / 2f

        val grosorBorde = tamano * 0.08f

        // Borde exterior del estado

        paint.color = colorBorde

        canvas.drawCircle(
            centro,
            centro,
            centro,
            paint
        )

        // Separación blanca entre la foto y el borde

        paint.color = Color.WHITE

        canvas.drawCircle(
            centro,
            centro,
            centro - grosorBorde,
            paint
        )

        // Espacio interior para la fotografía

        val margen = grosorBorde + tamano * 0.035f

        val rectangulo = RectF(
            margen,
            margen,
            tamano - margen,
            tamano - margen
        )

        // Dibujar la fotografía circular

        canvas.drawBitmap(
            foto,
            null,
            rectangulo,
            paint
        )

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }


// Verificar que la consulta siga siendo válida

    private fun cargaVigente(idCarga: Int): Boolean {
        return idCarga == cargaMapaId &&
                !isFinishing &&
                !isDestroyed
    }

    // ================= MAPA LISTO =================
    @SuppressLint("MissingPermission")
    override fun onMapReady(googleMap: GoogleMap) {

        mMap = googleMap

        // InfoWindow personalizada (cuando se toca un marcador)
        mMap.setInfoWindowAdapter(ReporteInfoWindowAdapter(this))

        // Permite abrir ventana de info al tocar marcador
        mMap.setOnMarkerClickListener { marker ->
            marker.showInfoWindow()
            true
        }

        mMap.setOnCameraIdleListener {
            actualizarModoMarcadoresSegunZoom()
        }
        // Click en ventana de información del marcador
        mMap.setOnInfoWindowClickListener { marker ->

            val datos = marker.tag as? Map<*, *>
            val reporteId = datos?.get("reporteId") as? String

            if (reporteId != null) {

                val intent = Intent(
                    this,
                    Activity_registro_avistamiento::class.java
                )

                // Se envía información del reporte al registro de avistamiento
                intent.putExtra("reporteId", reporteId)
                intent.putExtra("nombreMascota", datos?.get("nombre") as? String ?: "")

                startActivity(intent)
            }
        }

        // ================= UBICACIÓN ACTUAL =================
        // ================= CONFIGURACIÓN DEL MAPA =================

        mMap.uiSettings.isZoomControlsEnabled = true
        mMap.uiSettings.isCompassEnabled = true

// Ubicación inicial de referencia: México
        mMap.moveCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(23.6345, -102.5528),
                5f
            )
        )
    // Cargar publicaciones independientemente del permiso
            recargarPublicacionesMapa()

    // Activar la ubicación del usuario si tiene permisos
            if (tienePermisoUbicacion()) {
                activarUbicacion()
            } else {
                pedirPermisoUbicacion()
            }

        // ================= FOTO DE PERFIL =================

        val btnPerfil = findViewById<ImageButton>(R.id.BtnPerfil)
        val usuario = FirebaseAuth.getInstance().currentUser

        if (usuario != null) {

            FirebaseFirestore.getInstance()
                .collection("usuarios")
                .document(usuario.uid)
                .get()
                .addOnSuccessListener { doc ->

                    val fotoPerfil = doc.getString("fotoPerfil")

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

        btnPerfil.setOnClickListener {
            startActivity(Intent(this, ActivityPerfil::class.java))
        }
    }


// ================= LIMPIAR SOLICITUDES DE FOTOS =================

    private fun limpiarFotosMarcadores() {

        val solicitudes = cargasFotos.values.toList()

        cargasFotos.clear()

        fotosAplicadas.clear()

        solicitudes.forEach { target ->

            glideMarcadores.clear(target)
        }
    }


// ================= RESTAURAR MARCADOR NORMAL =================

    private fun restaurarMarcador(marker: Marker) {

        // Cancelar la solicitud de imagen

        cargasFotos.remove(marker)?.let { target ->

            glideMarcadores.clear(target)
        }

        // Restaurar únicamente si mostraba una fotografía

        if (!fotosAplicadas.remove(marker)) return

        val datos = marker.tag as? Map<*, *>

        val estado = datos?.get("estado")
            ?.toString() ?: "Perdido"

        marker.setIcon(
            BitmapDescriptorFactory.defaultMarker(
                obtenerColorMarcador(estado)
            )
        )

        marker.setAnchor(0.5f, 1f)
    }


// ================= CARGAR FOTO DEL MARCADOR =================

    private fun cargarFotoMarcador(marker: Marker) {

        val datos = marker.tag as? Map<*, *> ?: return

        val imagenUrl = datos["imagenesUrl"]
            ?.toString().orEmpty()

        val estado = datos["estado"]
            ?.toString() ?: "Perdido"

        // Si no existe fotografía, conservar el marcador normal

        if (imagenUrl.isBlank()) return

        // Evitar solicitudes duplicadas

        if (marker in fotosAplicadas ||
            cargasFotos.containsKey(marker)
        ) return

        // Convertir 48 dp a píxeles

        val tamano = (
                48 * resources.displayMetrics.density
                ).toInt().coerceAtLeast(1)

        val colorBorde = obtenerColorBorde(estado)

        val claveCache = "$imagenUrl|$colorBorde|$tamano"

        // Comprobar si el icono ya existe en caché

        val iconoGuardado = cacheIconos.get(claveCache)

        if (iconoGuardado != null) {

            marker.setIcon(iconoGuardado)

            marker.setAnchor(0.5f, 0.5f)

            fotosAplicadas.add(marker)

            return
        }

        // Cargar la fotografía de forma asíncrona

        val target = object : CustomTarget<Bitmap>(
            tamano,
            tamano
        ) {

            override fun onResourceReady(
                resource: Bitmap,
                transition: Transition<in Bitmap>?
            ) {

                // Evitar actualizar marcadores eliminados
                // o solicitudes que ya fueron canceladas

                if (isFinishing || isDestroyed) return

                if (cargasFotos[marker] !== this) return

                if (marker !in marcadoresReportes) return

                val icono = crearIconoConFoto(
                    resource,
                    colorBorde,
                    tamano
                )

                // Guardar el icono generado

                cacheIconos.put(claveCache, icono)

                // Aplicar la fotografía al marcador

                marker.setIcon(icono)

                marker.setAnchor(0.5f, 0.5f)

                fotosAplicadas.add(marker)
            }

            override fun onLoadCleared(
                placeholder: Drawable?
            ) {
                // No conservamos referencias al bitmap de Glide
            }
        }

        // Registrar la solicitud antes de iniciarla

        cargasFotos[marker] = target

        glideMarcadores
            .asBitmap()
            .load(imagenUrl)
            .circleCrop()
            .into(target)
    }



// ================= COLORES DE LOS MARCADORES =================

    private fun obtenerColorMarcador(estado: String): Float {

        return when (estado.trim().lowercase()) {

            "perdido" ->
                BitmapDescriptorFactory.HUE_RED

            "visto" ->
                BitmapDescriptorFactory.HUE_AZURE

            "encontrado", "en resguardo" ->
                BitmapDescriptorFactory.HUE_GREEN

            else ->
                BitmapDescriptorFactory.HUE_VIOLET
        }
    }

// ================= COLORES DEL BORDE DE LAS FOTOS =================

    private fun obtenerColorBorde(estado: String): Int {

        return when (estado.trim().lowercase()) {

            "perdido" ->
                Color.parseColor("#C62828")

            "visto" ->
                Color.parseColor("#1565C0")

            "encontrado", "en resguardo" ->
                Color.parseColor("#2E7D32")

            else ->
                Color.parseColor("#6A1B9A")
        }
    }


// ================= REPORTES EN MAPA =================

    private fun cargarReportesEnMapa(idCarga: Int) {

        db.collection("reportes")
            .get()
            .addOnSuccessListener { documentos ->

                if (!cargaVigente(idCarga)) {
                    return@addOnSuccessListener
                }

                // Eliminar los marcadores anteriores
                // únicamente cuando la consulta sea exitosa.

                limpiarFotosMarcadores()

                marcadoresReportes.forEach { it.remove() }
                marcadoresReportes.clear()

                for (documento in documentos) {

                    val lat = documento.getDouble("latitud")
                    val lng = documento.getDouble("longitud")

                    val nombre = documento.getString("nombreMascota")
                        ?: "Sin nombre"

                    val estado = documento.getString("estadoMascota")
                        ?: "Perdido"

                    val reporteId = documento.id

                    val imagenUrl =
                        (documento.get("imagenesUrl") as? List<*>)
                            ?.firstOrNull()?.toString() ?: ""

                    // Validar coordenadas

                    if (lat == null || lng == null) continue

                    if (lat !in -90.0..90.0 ||
                        lng !in -180.0..180.0
                    ) continue

                    if (lat == 0.0 && lng == 0.0) continue

                    val posicion = LatLng(lat, lng)

                    // Conservar los colores actuales

                    val colorMarcador = obtenerColorMarcador(estado)

                    val marker = mMap.addMarker(
                        MarkerOptions()
                            .position(posicion)
                            .title(nombre)
                            .snippet("Estado: $estado")
                            .icon(
                                BitmapDescriptorFactory.defaultMarker(
                                    colorMarcador
                                )
                            )
                    )

                    marker?.let {

                        it.tag = mapOf(
                            "reporteId" to reporteId,
                            "nombre" to nombre,
                            "estado" to estado,
                            "imagenesUrl" to imagenUrl
                        )

                        marcadoresReportes.add(it)

                    }
                }
                actualizarModoMarcadoresSegunZoom()
            }

            .addOnFailureListener { excepcion ->

                if (!cargaVigente(idCarga)) {
                    return@addOnFailureListener
                }

                Log.e(
                    "HachiMapa",
                    "Error al cargar reportes",
                    excepcion
                )

                Toast.makeText(
                    this,
                    "No se pudieron actualizar los reportes",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

// ================= ACTUALIZAR MARCADORES SEGÚN ZOOM =================

    private fun actualizarModoMarcadoresSegunZoom() {

        if (!::mMap.isInitialized) return

        if (isFinishing || isDestroyed) return

        val zoomActual = mMap.cameraPosition.zoom

        val marcadoresVisibles = if (
            zoomActual >= ZOOM_MOSTRAR_FOTOS
        ) {

            val proyeccion = mMap.projection

            val limites = proyeccion
                .visibleRegion.latLngBounds

            val centro = proyeccion.toScreenLocation(
                mMap.cameraPosition.target
            )

            marcadoresReportes

                .filter { marker ->
                    limites.contains(marker.position)
                }

                // Priorizar los reportes cercanos
                // al centro de la pantalla

                .sortedBy { marker ->

                    val punto = proyeccion.toScreenLocation(
                        marker.position
                    )

                    val dx = (punto.x - centro.x).toDouble()
                    val dy = (punto.y - centro.y).toDouble()

                    dx * dx + dy * dy
                }

                // Evitar saturar el mapa con fotografías

                .take(40)

                .toSet()

        } else {

            emptySet<Marker>()
        }

        // Marcadores que tienen una foto o están cargándola

        val marcadoresConImagen =
            (fotosAplicadas + cargasFotos.keys).toSet()

        // Restaurar los que ya no deben mostrar fotografías

        for (marker in marcadoresConImagen) {

            if (marker !in marcadoresVisibles) {

                restaurarMarcador(marker)
            }
        }

        // Cargar fotografías de los reportes visibles

        for (marker in marcadoresVisibles) {

            cargarFotoMarcador(marker)
        }
    }



// ================= AVISTAMIENTOS EN MAPA =================

    private fun cargarAvistamientosEnMapa(idCarga: Int) {

        db.collection("avistamientos")
            .get()
            .addOnSuccessListener { documentos ->

                if (!cargaVigente(idCarga)) {
                    return@addOnSuccessListener
                }

                // Eliminar los marcadores anteriores
                marcadoresAvistamientos.forEach { it.remove() }
                marcadoresAvistamientos.clear()

                for (documento in documentos) {

                    val lat = documento.getDouble("latitud")
                    val lng = documento.getDouble("longitud")

                    val tipo = documento.getString("tipoMascota")
                        ?: "Avistamiento"

                    val desc = documento.getString("descripcion")
                        ?: ""

                    // Validar coordenadas

                    if (lat == null || lng == null) continue

                    if (lat !in -90.0..90.0 ||
                        lng !in -180.0..180.0
                    ) continue

                    if (lat == 0.0 && lng == 0.0) continue

                    val posicion = LatLng(lat, lng)

                    // Crear marcador de avistamiento

                    val marker = mMap.addMarker(
                        MarkerOptions()
                            .position(posicion)
                            .title("Pista: $tipo")
                            .snippet(desc)
                            .icon(
                                BitmapDescriptorFactory.defaultMarker(
                                    BitmapDescriptorFactory.HUE_AZURE
                                )
                            )
                    )

                    marker?.let {
                        marcadoresAvistamientos.add(it)
                    }
                }
            }

            .addOnFailureListener { excepcion ->

                if (!cargaVigente(idCarga)) {
                    return@addOnFailureListener
                }

                Log.e(
                    "HachiMapa",
                    "Error al cargar avistamientos",
                    excepcion
                )

                Toast.makeText(
                    this,
                    "No se pudieron actualizar los avistamientos",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // ================= PERMISOS =================

// ================= VERIFICAR PERMISOS =================

    private fun tienePermisoUbicacion(): Boolean {

        val permisoPreciso = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val permisoAproximado = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return permisoPreciso || permisoAproximado
    }

// ================= SOLICITAR PERMISOS =================

    private fun pedirPermisoUbicacion() {

        if (!tienePermisoUbicacion()) {

            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                LOCATION_PERMISSION_REQUEST
            )
        }
    }

// ================= RESULTADO DE PERMISOS =================

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {

        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == LOCATION_PERMISSION_REQUEST) {

            if (tienePermisoUbicacion()) {

                activarUbicacion()

            } else {

                Toast.makeText(
                    this,
                    "Puedes consultar los reportes sin compartir tu ubicación",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

// ================= ACTIVAR UBICACIÓN =================

    @SuppressLint("MissingPermission")
    private fun activarUbicacion() {

        if (!::mMap.isInitialized) return

        if (!tienePermisoUbicacion()) return

        try {

            mMap.isMyLocationEnabled = true

            mMap.uiSettings.isMyLocationButtonEnabled = true

            val fusedLocationClient =
                LocationServices.getFusedLocationProviderClient(this)

            val permisoPreciso = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            val prioridad = if (permisoPreciso) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }

            fusedLocationClient.getCurrentLocation(
                prioridad,
                null
            ).addOnSuccessListener { location ->

                if (isFinishing || isDestroyed) {
                    return@addOnSuccessListener
                }

                if (location != null) {

                    val ubicacionActual = LatLng(
                        location.latitude,
                        location.longitude
                    )

                    mMap.animateCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            ubicacionActual,
                            if (permisoPreciso) 15f else 12f
                        )
                    )

                } else {

                    Toast.makeText(
                        this,
                        "No se pudo obtener tu ubicación. Verifica que la ubicación del dispositivo esté activada.",
                        Toast.LENGTH_LONG
                    ).show()
                }

            }.addOnFailureListener {

                Toast.makeText(
                    this,
                    "Error al obtener tu ubicación",
                    Toast.LENGTH_SHORT
                ).show()
            }

        } catch (e: SecurityException) {

            Toast.makeText(
                this,
                "No se cuenta con permiso de ubicación",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
// ================= LIBERAR RECURSOS =================

    override fun onDestroy() {

        limpiarFotosMarcadores()

        cacheIconos.evictAll()

        super.onDestroy()
    }
}