package com.example.hachiapp.Activity

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.ImageButton
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.resource.bitmap.CircleCrop
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte
import com.example.hachiapp.adapters.ReporteAdapter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.android.material.chip.ChipGroup
import java.text.SimpleDateFormat
import java.util.Locale
import android.util.Log

class ActivityInicio : AppCompatActivity() {

    // Lista completa de reportes
    private val listaReportesCompleta = mutableListOf<Reporte>()

    // Lista completa de avistamientos
    private val listaAvistamientos = mutableListOf<Reporte>()

    // Lista de reportes filtrados
    private val listaReportesFiltrada = mutableListOf<Reporte>()

    private lateinit var adapter: ReporteAdapter

    // Filtros activos
    private var filtroEstado: String? = null
    private var textoBusqueda: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_inicio)

        // ================= MENÚ INFERIOR =================

        MenuInferior.configurar(this, "inicio")

        // ================= RECYCLER VIEW =================

        val recycler = findViewById<RecyclerView>(
            R.id.recyclerReportes
        )

        // Mostrar los reportes en tres columnas
        recycler.layoutManager = GridLayoutManager(this, 3)

        recycler.setHasFixedSize(false)

        recycler.isNestedScrollingEnabled = false

        // ================= ADAPTADOR =================

        adapter = ReporteAdapter(listaReportesFiltrada) { reporte ->


// Abrir detalles si es un avistamiento

            if (reporte.esAvistamiento) {

                val intent = Intent(
                    this,
                    ActivityDetalleAvistamiento::class.java
                ).apply {

                    putExtra("descripcion", reporte.descripcion)
                    putExtra("direccion", reporte.direccion)
                    putExtra("tipoMascota", reporte.nombreMascota)
                    putExtra("imagenUrl", reporte.imagenesUrl.firstOrNull() ?: "")
                    putExtra("desdeInicio", true)
                }

                startActivity(intent)

                return@ReporteAdapter
            }


            val intent = Intent(
                this,
                ActivityVolante::class.java
            ).apply {

                putExtra("reporteId", reporte.id)
                putExtra("nombreMascota", reporte.nombreMascota)
                putExtra("razaMascota", reporte.razaMascota)
                putExtra("edadMascota", reporte.edadMascota)
                putExtra("tamano", reporte.tamano)
                putExtra("colorMascota", reporte.colorMascota)
                putExtra("descripcion", reporte.descripcion)
                putExtra("fechaExtravio", reporte.fechaExtravio)
                putExtra("estadoMascota", reporte.estadoMascota)
                putExtra("latitud", reporte.latitud)
                putExtra("longitud", reporte.longitud)
                putExtra("usuarioId", reporte.usuarioId)
                putExtra("recompensa", reporte.recompensa)
                putExtra("direccion", reporte.direccion)

                // Imagen principal de la mascota

                if (reporte.imagenesUrl.isNotEmpty()) {

                    putExtra(
                        "imagenUrl",
                        reporte.imagenesUrl[0]
                    )
                }
            }

            startActivity(intent)

            overridePendingTransition(
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
        }

        recycler.adapter = adapter

        // ================= CARGAR REPORTES =================

        FirebaseFirestore.getInstance()
            .collection("reportes")
            .addSnapshotListener { resultado, error ->

                if (error != null) {
                    return@addSnapshotListener
                }

                listaReportesCompleta.clear()

                resultado?.forEach { documento ->

                    val reporte = documento
                        .toObject(Reporte::class.java)
                        .copy(id = documento.id)

                    listaReportesCompleta.add(reporte)
                }

                aplicarFiltros()
            }


// ================= CARGAR AVISTAMIENTOS =================

        FirebaseFirestore.getInstance()
            .collection("avistamientos")
            .addSnapshotListener { resultado, error ->

                if (error != null) {
                    Log.e("ActivityInicio", "Error al cargar avistamientos", error)
                    return@addSnapshotListener
                }

                listaAvistamientos.clear()

                resultado?.forEach { documento ->

                    val imagenUrl =
                        documento.getString("imagenUrl") ?: ""

                    val fecha =
                        documento.getTimestamp("fechaAvistamiento")

                    val fechaTexto = fecha?.let {
                        SimpleDateFormat(
                            "dd/MM/yyyy",
                            Locale.getDefault()
                        ).format(it.toDate())
                    } ?: ""

                    val avistamiento = Reporte(
                        id = documento.id,
                        usuarioId = documento.getString("usuarioId") ?: "",
                        nombreMascota = documento.getString("tipoMascota")
                            ?: "Mascota",
                        estadoMascota = "Visto",
                        descripcion = documento.getString("descripcion") ?: "",
                        direccion = documento.getString("direccion") ?: "",
                        latitud = documento.getDouble("latitud") ?: 0.0,
                        longitud = documento.getDouble("longitud") ?: 0.0,
                        fechaExtravio = fechaTexto,
                        fechaPublicacion = fecha,
                        imagenesUrl = if (imagenUrl.isNotBlank()) {
                            listOf(imagenUrl)
                        } else {
                            emptyList()
                        },
                        esAvistamiento = true
                    )

                    listaAvistamientos.add(avistamiento)
                }

                aplicarFiltros()
            }


        // ================= FOTO DE PERFIL =================

        val btnPerfil = findViewById<ImageButton>(
            R.id.BtnPerfil
        )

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

        // ================= ABRIR PERFIL =================

        btnPerfil.setOnClickListener {

            startActivity(
                Intent(this, ActivityPerfil::class.java)
            )

            overridePendingTransition(
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
        }

        // ================= BUSCADOR =================

        val txtBuscar = findViewById<EditText>(
            R.id.txtBuscar
        )

        txtBuscar.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) = Unit

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {

                textoBusqueda = s?.toString()?.trim() ?: ""

                aplicarFiltros()
            }

            override fun afterTextChanged(
                s: Editable?
            ) = Unit
        })

        // ================= FILTROS =================

        val grupoFiltros = findViewById<ChipGroup>(
            R.id.grupoFiltros
        )

        grupoFiltros.setOnCheckedStateChangeListener { _, ids ->

            filtroEstado = when (ids.firstOrNull()) {

                R.id.filtroPerdido -> "perdido"

                R.id.filtroVisto -> "visto"

                R.id.filtroEncontrado -> "encontrado"

                else -> null
            }

            aplicarFiltros()
        }
    } // Cierre del método onCreate()

    // ================= APLICAR FILTROS =================

    private fun aplicarFiltros() {

        val query = textoBusqueda.lowercase()

        val resultado = (listaReportesCompleta + listaAvistamientos)
            .sortedByDescending { it.fechaPublicacion }
            .filter { reporte ->

            val coincideEstado = filtroEstado == null ||
                    reporte.estadoMascota.lowercase() == filtroEstado

            val coincideTexto = query.isEmpty() ||
                    reporte.nombreMascota.lowercase().contains(query) ||
                    reporte.razaMascota.lowercase().contains(query) ||
                    reporte.colorMascota.lowercase().contains(query) ||
                    reporte.fechaExtravio.lowercase().contains(query) ||
                    reporte.direccion.lowercase().contains(query) ||
                    reporte.tamano.lowercase().contains(query) ||
                    reporte.descripcion.lowercase().contains(query) ||
                    reporte.estadoMascota.lowercase().contains(query)

            coincideEstado && coincideTexto
        }

        // Actualizar los reportes visibles

        listaReportesFiltrada.clear()

        listaReportesFiltrada.addAll(resultado)

        adapter.notifyDataSetChanged()
    }
}