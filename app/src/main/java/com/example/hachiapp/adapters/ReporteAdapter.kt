package com.example.hachiapp.adapters

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.hachiapp.Activity.Activity_registro_avistamiento
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte

class ReporteAdapter(
    private val lista: List<Reporte>,
    private val onDetalleClick: (Reporte) -> Unit = {}
) : RecyclerView.Adapter<ReporteAdapter.ReporteViewHolder>() {

    // ================= VISTAS DE LA TARJETA =================

    class ReporteViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        val imgMascota: ImageView =
            itemView.findViewById(R.id.imgMascota)

        val txtNombre: TextView =
            itemView.findViewById(R.id.txtNombre)

        val txtFecha: TextView =
            itemView.findViewById(R.id.txtFecha)

        val txtTipo: TextView =
            itemView.findViewById(R.id.txtTipo)

        val txtVistas: TextView =
            itemView.findViewById(R.id.txtVistas)

        val btnDetalle: Button =
            itemView.findViewById(R.id.btnDetalle)

        val btnRegistrarAvistamiento: Button =
            itemView.findViewById(R.id.btnRegistrarAvistamiento)
    }

    // ================= CREAR TARJETA =================

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ReporteViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_reporte, parent, false)

        return ReporteViewHolder(view)
    }

    // ================= MOSTRAR INFORMACIÓN =================

    override fun onBindViewHolder(
        holder: ReporteViewHolder,
        position: Int
    ) {

        val reporte = lista[position]

        val contexto = holder.itemView.context

        // Nombre de la mascota
        holder.txtNombre.text = if (reporte.esAvistamiento) {
            "Avistamiento: ${reporte.nombreMascota}"
        } else {
            reporte.nombreMascota.ifBlank { "Sin nombre" }
        }

        // Fecha del reporte
        holder.txtFecha.text = reporte.fechaExtravio

        // Estado de la mascota
        holder.txtTipo.text = reporte.estadoMascota

        // Ocultar contador de vistas
        holder.txtVistas.visibility = View.GONE

        // ================= COLORES DEL ESTADO =================

        val estado = reporte.estadoMascota.trim().lowercase()

        val colorFondo: String
        val colorTexto: String

        when (estado) {

            "perdido" -> {

                colorFondo = "#FBE7E7"
                colorTexto = "#C62828"
            }

            "visto" -> {

                colorFondo = "#c8f4fa"
                colorTexto = "#010103"
            }

            "encontrado", "en resguardo" -> {

                colorFondo = "#E4F3E5"
                colorTexto = "#2E7D32"
            }

            else -> {

                colorFondo = "#EEEEEE"
                colorTexto = "#555555"
            }
        }

        // Fondo redondeado del estado

        val fondoEstado = GradientDrawable()

        fondoEstado.setColor(
            Color.parseColor(colorFondo)
        )

        fondoEstado.cornerRadius =
            6f * contexto.resources.displayMetrics.density

        holder.txtTipo.background = fondoEstado

        holder.txtTipo.setTextColor(
            Color.parseColor(colorTexto)
        )

        // ================= IMAGEN DE LA MASCOTA =================

        val imagenUrl = reporte.imagenesUrl.firstOrNull()

        Glide.with(holder.itemView)
            .load(imagenUrl)
            .placeholder(R.drawable.foto)
            .error(R.drawable.foto)
            .fallback(R.drawable.foto)
            .centerCrop()
            .into(holder.imgMascota)

        // ================= VER DETALLES =================

        holder.btnDetalle.setOnClickListener {

            onDetalleClick(reporte)
        }

        // También permite abrir detalles
        // al tocar la fotografía.

        holder.imgMascota.setOnClickListener {

            onDetalleClick(reporte)
        }

        // ================= REGISTRAR AVISTAMIENTO =================

        val permiteAvistamiento =
            !reporte.esAvistamiento &&
                    (estado == "perdido" || estado == "visto")

        // Mostrar el botón únicamente cuando
        // la mascota está perdida o ha sido vista.

        holder.btnRegistrarAvistamiento.visibility =
            if (permiteAvistamiento) {
                View.VISIBLE
            } else {
                View.INVISIBLE
            }

        holder.btnRegistrarAvistamiento.isEnabled =
            permiteAvistamiento

        holder.btnRegistrarAvistamiento.setOnClickListener {

            if (reporte.id.isBlank()) {

                Toast.makeText(
                    contexto,
                    "No se pudo identificar el reporte",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val intent = Intent(
                contexto,
                Activity_registro_avistamiento::class.java
            )

            // Enviar los datos de la mascota seleccionada

            intent.putExtra(
                "reporteId",
                reporte.id
            )

            intent.putExtra(
                "nombreMascota",
                reporte.nombreMascota
            )

            contexto.startActivity(intent)
        }
    }

    // ================= TOTAL DE REPORTES =================

    override fun getItemCount(): Int {

        return lista.size
    }
}
