package com.example.hachiapp.Activity

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.ImageButton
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

class ActivityMapa : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap

    // Permiso de ubicación
    private val LOCATION_PERMISSION_REQUEST = 1

    // Base de datos
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_mapa)

        // ================= NUEVO MENÚ INFERIOR =================

        MenuInferior.configurar(this, "mapa")

        // ================= MAPA =================

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.mapa) as SupportMapFragment

        mapFragment.getMapAsync(this)

        // Solicitar permiso de ubicación
        pedirPermisoUbicacion()
    }

    override fun onResume() {
        super.onResume()

        // Actualizar el mapa al regresar a la pantalla
        if (::mMap.isInitialized) {

            mMap.clear()

            cargarReportesEnMapa()
            cargarAvistamientosEnMapa()
        }
    }

    // ================= MAPA LISTO =================

    @SuppressLint("MissingPermission")
    override fun onMapReady(googleMap: GoogleMap) {

        mMap = googleMap

        // Ventana personalizada de los marcadores
        mMap.setInfoWindowAdapter(
            ReporteInfoWindowAdapter(this)
        )

        // Mostrar información al tocar un marcador
        mMap.setOnMarkerClickListener { marker ->

            marker.showInfoWindow()

            true
        }

        // Abrir registro de avistamiento
        mMap.setOnInfoWindowClickListener { marker ->

            val datos = marker.tag as? Map<*, *>

            val reporteId =
                datos?.get("reporteId") as? String

            if (reporteId != null) {

                val intent = Intent(
                    this,
                    Activity_registro_avistamiento::class.java
                )

                intent.putExtra(
                    "reporteId",
                    reporteId
                )

                intent.putExtra(
                    "nombreMascota",
                    datos?.get("nombre") as? String ?: ""
                )

                startActivity(intent)
            }
        }

        // ================= UBICACIÓN ACTUAL =================

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {

            mMap.isMyLocationEnabled = true

            val fusedLocationClient =
                LocationServices.getFusedLocationProviderClient(this)

            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                null
            ).addOnSuccessListener { location ->

                if (location != null) {

                    val ubicacionActual = LatLng(
                        location.latitude,
                        location.longitude
                    )

                    mMap.moveCamera(
                        CameraUpdateFactory.newLatLngZoom(
                            ubicacionActual,
                            15f
                        )
                    )
                }
            }
        }

        // Cargar marcadores independientemente
        // del permiso de ubicación del usuario
        cargarReportesEnMapa()
        cargarAvistamientosEnMapa()

        // ================= FOTO DE PERFIL =================

        val btnPerfil =
            findViewById<ImageButton>(R.id.BtnPerfil)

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

        // Abrir perfil
        btnPerfil.setOnClickListener {

            startActivity(
                Intent(this, ActivityPerfil::class.java)
            )
        }
    }

    // ================= REPORTES EN MAPA =================

    private fun cargarReportesEnMapa() {

        db.collection("reportes")
            .get()
            .addOnSuccessListener { documentos ->

                for (documento in documentos) {

                    val lat = documento.getDouble("latitud")
                    val lng = documento.getDouble("longitud")

                    val nombre =
                        documento.getString("nombreMascota")
                            ?: "Sin nombre"

                    val estado =
                        documento.getString("estadoMascota")
                            ?: "Perdido"

                    val reporteId = documento.id

                    // Primera imagen del reporte
                    val imagenUrl =
                        (documento.get("imagenesUrl") as? List<*>)
                            ?.firstOrNull()
                            ?.toString() ?: ""

                    if (lat != null &&
                        lng != null &&
                        lat != 0.0 &&
                        lng != 0.0
                    ) {

                        val posicion = LatLng(lat, lng)

                        // Color según el estado de la mascota
                        val colorMarcador = when (estado.lowercase()) {

                            "perdido" ->
                                BitmapDescriptorFactory.HUE_RED

                            "visto" ->
                                BitmapDescriptorFactory.HUE_YELLOW

                            "en resguardo", "encontrado" ->
                                BitmapDescriptorFactory.HUE_GREEN

                            else ->
                                BitmapDescriptorFactory.HUE_RED
                        }

                        val marker = mMap.addMarker(
                            MarkerOptions()
                                .position(posicion)
                                .title(nombre)
                                .snippet("Estado: $estado")
                                .icon(
                                    BitmapDescriptorFactory
                                        .defaultMarker(colorMarcador)
                                )
                        )

                        // Información adicional del marcador
                        marker?.tag = mapOf(
                            "reporteId" to reporteId,
                            "nombre" to nombre,
                            "estado" to estado,
                            "imagenesUrl" to imagenUrl
                        )
                    }
                }
            }
    }

    // ================= AVISTAMIENTOS EN MAPA =================

    private fun cargarAvistamientosEnMapa() {

        db.collection("avistamientos")
            .get()
            .addOnSuccessListener { documentos ->

                for (documento in documentos) {

                    val lat = documento.getDouble("latitud")
                    val lng = documento.getDouble("longitud")

                    val tipo =
                        documento.getString("tipoMascota")
                            ?: "Avistamiento"

                    val desc =
                        documento.getString("descripcion") ?: ""

                    if (lat != null &&
                        lng != null &&
                        lat != 0.0 &&
                        lng != 0.0
                    ) {

                        val posicion = LatLng(lat, lng)

                        mMap.addMarker(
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
                    }
                }
            }
    }

    // ================= PERMISOS =================

    private fun pedirPermisoUbicacion() {

        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION
                ),
                LOCATION_PERMISSION_REQUEST
            )
        }
    }
}
