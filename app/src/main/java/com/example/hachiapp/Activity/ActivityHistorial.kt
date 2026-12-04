
package com.example.hachiapp.Activity

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.example.hachiapp.BD.ReporteRepository
import com.example.hachiapp.R
import com.example.hachiapp.adapters.HistorialReportesAdapter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ActivityHistorial : AppCompatActivity() {

    // Repositorio de reportes
    private val reporteRepository = ReporteRepository()

    // Adaptador de mis reportes
    private lateinit var historialAdapter: HistorialReportesAdapter

    private lateinit var recyclerView: RecyclerView

    // Tarjeta para usuarios sin publicaciones
    private lateinit var cardSinReportes: CardView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContentView(R.layout.activity_historial)

        // ================= MENÚ INFERIOR =================

        MenuInferior.configurar(this, "historial")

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

        recyclerView = findViewById(R.id.recyclerViewHistorial)

        recyclerView.layoutManager = LinearLayoutManager(this)

        historialAdapter = HistorialReportesAdapter()

        recyclerView.adapter = historialAdapter

        // ================= TARJETA SIN REPORTES =================

        cardSinReportes = findViewById(R.id.cardSinReportes)

        cardSinReportes.visibility = View.GONE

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

                    if (!fotoPerfil.isNullOrEmpty() &&
                        fotoPerfil.startsWith("http")
                    ) {

                        Glide.with(this)
                            .load(fotoPerfil)
                            .transform(CircleCrop())
                            .placeholder(R.drawable.perfil)
                            .error(R.drawable.perfil)
                            .into(btnPerfil)
                    }
                }
        }

        // ================= ACCESO AL PERFIL =================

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

    // ================= ACTUALIZAR MIS REPORTES =================

    override fun onResume() {
        super.onResume()

        // Actualizar los reportes al regresar a esta pantalla.
        // Permite visualizar los cambios después de editar
        // una publicación existente.

        cargarHistorial()
    }

    // ================= CARGAR MIS REPORTES =================

    private fun cargarHistorial() {

        // Ocultar el mensaje mientras se cargan los datos
        cardSinReportes.visibility = View.GONE

        reporteRepository.obtenerReportesUsuario(

            onSuccess = { listaReportes ->

                // Actualizar la lista con los datos de Firebase
                historialAdapter.actualizarLista(listaReportes)

                if (listaReportes.isEmpty()) {

                    // Ocultar la lista
                    recyclerView.visibility = View.GONE

                    // Mostrar el mensaje de publicaciones vacías
                    cardSinReportes.visibility = View.VISIBLE

                } else {

                    // Mostrar los reportes del usuario
                    recyclerView.visibility = View.VISIBLE

                    // Ocultar el mensaje de publicaciones vacías
                    cardSinReportes.visibility = View.GONE
                }
            },

            onError = { excepcion ->

                // Un error de carga no significa
                // que el usuario no tenga reportes.

                cardSinReportes.visibility = View.GONE

                Toast.makeText(
                    this,
                    "Error al cargar mis reportes: ${excepcion.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }
}
