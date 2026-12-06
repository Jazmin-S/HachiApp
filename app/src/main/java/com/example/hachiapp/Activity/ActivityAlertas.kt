package com.example.hachiapp.Activity

import android.content.Intent
import android.os.Bundle
import android.widget.ImageButton
import android.widget.TextView
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.example.hachiapp.Adapter.AlertaAdapter
import com.example.hachiapp.Model.Alerta
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ListenerRegistration
import com.example.hachiapp.BD.LecturasHachi
import com.example.hachiapp.models.Mensaje

class ActivityAlertas : AppCompatActivity() {

    private lateinit var recyclerAlertas: RecyclerView
    private lateinit var adapter: AlertaAdapter

    private val listaAlertas = mutableListOf<Alerta>()
    private val alertasGenerales = mutableListOf<Alerta>()
    private val alertasMensajes = mutableListOf<Alerta>()
    private var escuchaAlertas: ListenerRegistration? = null
    private var escuchaMensajes: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContentView(R.layout.activity_alertas)

        // ================= NUEVO MENÚ INFERIOR =================

        MenuInferior.configurar(this, "alertas")

        // ================= AJUSTE DE PANTALLA =================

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

        // ================= RECYCLER VIEW =================

        recyclerAlertas = findViewById(R.id.recyclerAlertas)

        adapter = AlertaAdapter(listaAlertas) alertaClick@{ alerta ->

            // La lectura pertenece al usuario actual, no a todos los usuarios.
            LecturasHachi.marcarLeida(this, tipoLectura(alerta), alerta.id)
            actualizarLista()

            if (alerta.tipo == "mensaje") {
                if (alerta.remitenteId.isBlank() || alerta.reporteId.isBlank()) return@alertaClick
                val intent = Intent(this, ActivityChat::class.java)
                intent.putExtra("reporteId", alerta.reporteId)
                intent.putExtra("receptorId", alerta.remitenteId)
                intent.putExtra("nombreMascota", alerta.nombreMascota)
                startActivity(intent)
                return@alertaClick
            }

            // ================= ALERTA DE REPORTE =================

            if (alerta.tipo == "reporte" || alerta.tipo == "actualizacion") {

                if (alerta.reporteId.isBlank()) return@alertaClick

                FirebaseFirestore.getInstance()
                    .collection("reportes")
                    .document(alerta.reporteId)
                    .get()
                    .addOnSuccessListener { doc ->

                        if (!doc.exists()) {
                            return@addOnSuccessListener
                        }

                        val reporte = doc.toObject(Reporte::class.java)
                            ?: return@addOnSuccessListener

                        val intent = Intent(
                            this,
                            ActivityVolante::class.java
                        )

                        intent.putExtra("reporteId", doc.id)
                        intent.putExtra("nombreMascota", reporte.nombreMascota)
                        intent.putExtra("razaMascota", reporte.razaMascota)
                        intent.putExtra("edadMascota", reporte.edadMascota)
                        intent.putExtra("tamano", reporte.tamano)
                        intent.putExtra("colorMascota", reporte.colorMascota)
                        intent.putExtra("descripcion", reporte.descripcion)
                        intent.putExtra("fechaExtravio", reporte.fechaExtravio)
                        intent.putExtra("estadoMascota", reporte.estadoMascota)
                        intent.putExtra("latitud", reporte.latitud)
                        intent.putExtra("longitud", reporte.longitud)
                        intent.putExtra("direccion", reporte.direccion)
                        intent.putExtra("usuarioId", reporte.usuarioId)
                        intent.putExtra("recompensa", reporte.recompensa)

                        // Imagen principal del reporte
                        if (reporte.imagenesUrl.isNotEmpty()) {

                            intent.putExtra(
                                "imagenUrl",
                                reporte.imagenesUrl[0]
                            )
                        }

                        startActivity(intent)
                    }

                // ================= ALERTA DE AVISTAMIENTO =================

            } else if (alerta.tipo == "avistamiento") {

                val avistamientoId = alerta.avistamientoId

                if (avistamientoId.isNullOrEmpty()) {
                    return@alertaClick
                }

                FirebaseFirestore.getInstance()
                    .collection("avistamientos")
                    .document(avistamientoId)
                    .get()
                    .addOnSuccessListener { doc ->

                        if (!doc.exists()) {
                            return@addOnSuccessListener
                        }

                        val intent = Intent(
                            this,
                            ActivityDetalleAvistamiento::class.java
                        )

                        intent.putExtra(
                            "descripcion",
                            doc.getString("descripcion")
                        )

                        intent.putExtra(
                            "direccion",
                            doc.getString("direccion")
                        )

                        intent.putExtra(
                            "tipoMascota",
                            doc.getString("tipoMascota")
                        )

                        intent.putExtra(
                            "imagenUrl",
                            doc.getString("imagenUrl")
                        )

                        intent.putExtra(
                            "latitud",
                            doc.getDouble("latitud") ?: 0.0
                        )

                        intent.putExtra(
                            "longitud",
                            doc.getDouble("longitud") ?: 0.0
                        )

                        startActivity(intent)
                    }
            }
        }

        recyclerAlertas.layoutManager = LinearLayoutManager(this)

        recyclerAlertas.adapter = adapter


        // ================= PESTAÑAS =================

        findViewById<TextView>(R.id.Mensajes).setOnClickListener {

            startActivity(
                Intent(this, ActivityMensajes::class.java)
            )

            overridePendingTransition(
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
        }

        // ================= FOTO DE PERFIL =================

        val btnPerfil = findViewById<ImageButton>(R.id.BtnPerfil)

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

        // Acceso al perfil
        btnPerfil.setOnClickListener {

            startActivity(
                Intent(this, ActivityPerfil::class.java)
            )

            overridePendingTransition(
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
        }
    }

    override fun onStart() {
        super.onStart()
        actualizarLista()
        cargarAlertas()
        cargarAlertasMensajes()
    }

    override fun onStop() {
        escuchaAlertas?.remove()
        escuchaMensajes?.remove()
        escuchaAlertas = null
        escuchaMensajes = null
        super.onStop()
    }

    private fun tipoLectura(alerta: Alerta): String =
        if (alerta.tipo == "mensaje") "mensaje" else "alerta"

    private fun actualizarLista() {
        listaAlertas.clear()
        listaAlertas.addAll((alertasGenerales + alertasMensajes).sortedByDescending {
            it.fecha?.toDate()?.time ?: 0L
        })
        listaAlertas.forEach { alerta ->
            alerta.leida = LecturasHachi.estaLeida(this, tipoLectura(alerta), alerta.id)
        }
        adapter.notifyDataSetChanged()
    }

    // ================= ALERTAS EN TIEMPO REAL =================
    private fun cargarAlertas() {
        escuchaAlertas = FirebaseFirestore.getInstance()
            .collection("alertas")
            .orderBy("fecha", Query.Direction.DESCENDING)
            .addSnapshotListener { value, error ->
                if (error != null) {
                    Log.e("ALERTAS", "Error al cargar alertas", error)
                    return@addSnapshotListener
                }
                alertasGenerales.clear()
                value?.documents?.forEach { documento ->
                    val alerta = documento.toObject(Alerta::class.java)
                    // Los mensajes se obtienen de su propia colección.
                    if (alerta != null && alerta.tipo != "mensaje") {
                        alerta.id = documento.id
                        alertasGenerales.add(alerta)
                    }
                }
                actualizarLista()
            }
    }

    // ================= NOTIFICACIONES DE MENSAJES =================
    private fun cargarAlertasMensajes() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        escuchaMensajes = FirebaseFirestore.getInstance()
            .collection("mensajes")
            .whereEqualTo("destinatarioId", uid)
            .addSnapshotListener { value, error ->
                if (error != null) {
                    Log.e("ALERTAS", "Error al cargar mensajes", error)
                    return@addSnapshotListener
                }
                alertasMensajes.clear()
                value?.documents?.forEach { documento ->
                    val mensaje = documento.toObject(Mensaje::class.java)
                        ?: return@forEach
                    if (mensaje.remitenteId == uid) return@forEach
                    val nombre = mensaje.nombreMascota.ifBlank { "Mascota" }
                    alertasMensajes.add(Alerta(
                        id = documento.id,
                        tipo = "mensaje",
                        titulo = "Nuevo mensaje · $nombre",
                        descripcion = mensaje.mensaje.ifBlank {
                            if (mensaje.imagenUrl.isNotBlank()) "Te enviaron una imagen"
                            else "Tienes un mensaje nuevo"
                        },
                        reporteId = mensaje.reporteId,
                        remitenteId = mensaje.remitenteId,
                        nombreMascota = nombre,
                        fecha = mensaje.fecha
                    ))
                }
                actualizarLista()
            }
    }
}
