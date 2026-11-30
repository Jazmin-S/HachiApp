
package com.example.hachiapp.adapters

import android.content.Intent
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.hachiapp.Activity.ActivityRegistroReporte
import com.example.hachiapp.BD.ReporteRepository
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte

class HistorialReportesAdapter(
    private var listaReportes: List<Reporte> = emptyList()
) : RecyclerView.Adapter<HistorialReportesAdapter.HistorialViewHolder>() {

    class HistorialViewHolder(view: View) : RecyclerView.ViewHolder(view) {

        val imgMascota: ImageView =
            view.findViewById(R.id.imgHistorialMascota)

        val txtNombre: TextView =
            view.findViewById(R.id.txtHistorialNombre)

        val txtFecha: TextView =
            view.findViewById(R.id.txtHistorialFecha)

        val txtUbicacion: TextView =
            view.findViewById(R.id.txtHistorialUbicacion)

        val txtEstado: TextView =
            view.findViewById(R.id.txtHistorialEstado)

        // NUEVO BOTÓN
        val btnEditarReporte: Button =
            view.findViewById(R.id.btnEditarReporte)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): HistorialViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_reporte_usuario, parent, false)

        return HistorialViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: HistorialViewHolder,
        position: Int
    ) {

        val reporte = listaReportes[position]

        // DATOS PRINCIPALES DEL REPORTE

        holder.txtNombre.text = reporte.nombreMascota

        holder.txtFecha.text =
            "Perdido el: ${reporte.fechaExtravio}"

        // UBICACIÓN

        holder.txtUbicacion.text =
            if (reporte.direccion.isNotEmpty()) {
                reporte.direccion
            } else {
                "Ubicación sin dirección"
            }

        // ESTADO ACTUAL DEL REPORTE

        val estado = reporte.estadoMascota

        holder.txtEstado.text = estado.uppercase()

        holder.txtEstado.setTextColor(
            when {
                estado.equals("Encontrado", ignoreCase = true) ->
                    Color.parseColor("#4CAF50")

                estado.equals("Visto", ignoreCase = true) ->
                    Color.parseColor("#0099FF")

                else ->
                    Color.parseColor("#C62828")
            }
        )

        // EDITAR REPORTE EXISTENTE

        holder.btnEditarReporte.setOnClickListener {

            val posicionActual = holder.bindingAdapterPosition

            if (posicionActual == RecyclerView.NO_POSITION) {
                return@setOnClickListener
            }

            val reporteSeleccionado = listaReportes[posicionActual]

            if (reporteSeleccionado.id.isBlank()) {

                Toast.makeText(
                    holder.itemView.context,
                    "No se pudo identificar el reporte",
                    Toast.LENGTH_SHORT
                ).show()

                return@setOnClickListener
            }

            val context = holder.itemView.context

            val intent = Intent(
                context,
                ActivityRegistroReporte::class.java
            )

            intent.putExtra("modoEdicion", true)
            intent.putExtra("reporteId", reporteSeleccionado.id)

            context.startActivity(intent)
        }

        // CAMBIAR ESTADO DEL REPORTE

        holder.txtEstado.setOnClickListener {

            val opciones = arrayOf(
                "Perdido",
                "Visto",
                "Encontrado"
            )

            android.app.AlertDialog.Builder(holder.itemView.context)
                .setTitle("Cambiar estado")
                .setItems(opciones) { _, index ->

                    val nuevoEstado = opciones[index]
                    val repository = ReporteRepository()

                    repository.actualizarEstado(
                        reporteId = reporte.id,
                        nuevoEstado = nuevoEstado,

                        onSuccess = {

                            listaReportes = listaReportes.map {

                                if (it.id == reporte.id) {
                                    it.copy(estadoMascota = nuevoEstado)
                                } else {
                                    it
                                }
                            }

                            notifyDataSetChanged()
                        },

                        onError = {

                            Toast.makeText(
                                holder.itemView.context,
                                "Error al actualizar: ${it.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
                .show()
        }

        // CARGAR IMAGEN PRINCIPAL

        if (reporte.imagenesUrl.isNotEmpty()) {

            val primeraImagenUrl = reporte.imagenesUrl.first()

            Glide.with(holder.itemView.context)
                .load(primeraImagenUrl)
                .centerCrop()
                .placeholder(R.drawable.images)
                .error(R.drawable.images)
                .into(holder.imgMascota)

        } else {

            Glide.with(holder.itemView.context)
                .clear(holder.imgMascota)

            holder.imgMascota.setImageResource(R.drawable.images)
        }
    }

    override fun getItemCount(): Int {
        return listaReportes.size
    }

    // ACTUALIZAR LISTA DE REPORTES

    fun actualizarLista(nuevaLista: List<Reporte>) {

        this.listaReportes = nuevaLista

        notifyDataSetChanged()
    }
}
