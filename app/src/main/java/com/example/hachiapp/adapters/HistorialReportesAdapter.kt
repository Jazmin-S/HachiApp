
package com.example.hachiapp.adapters

import android.content.Intent
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.hachiapp.Activity.ActivityRegistroReporte
import com.example.hachiapp.BD.ReporteRepository
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte

class HistorialReportesAdapter(
    private var listaReportes: List<Reporte> = emptyList()
) : RecyclerView.Adapter<HistorialReportesAdapter.HistorialViewHolder>() {

    private val repository = ReporteRepository()

    // Reportes que se están actualizando
    private val reportesEnActualizacion = mutableSetOf<String>()

    // ================= VIEW HOLDER =================

    class HistorialViewHolder(view: View) :
        RecyclerView.ViewHolder(view) {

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

        val btnEditarReporte: View =
            view.findViewById(R.id.btnEditarReporte)

        val btnCambiarEstado: View =
            view.findViewById(R.id.btnCambiarEstado)
    }

    // ================= CREAR TARJETA =================

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): HistorialViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(
                R.layout.item_reporte_usuario,
                parent,
                false
            )

        return HistorialViewHolder(view)
    }

    // ================= MOSTRAR REPORTE =================

    override fun onBindViewHolder(
        holder: HistorialViewHolder,
        position: Int
    ) {

        val reporte = listaReportes[position]
        val contexto = holder.itemView.context

        // Datos principales

        holder.txtNombre.text = reporte.nombreMascota

        holder.txtFecha.text =
            "Perdido el: ${reporte.fechaExtravio}"

        // Ubicación

        holder.txtUbicacion.text =
            if (reporte.direccion.isNotBlank()) {
                reporte.direccion
            } else {
                "Ubicación sin dirección"
            }

        // Estado actual

        val estado = reporte.estadoMascota.ifBlank {
            "Activo"
        }

        mostrarEstado(holder, estado)

        // Desactivar acciones mientras se actualiza

        val disponible =
            reporte.id !in reportesEnActualizacion

        holder.btnCambiarEstado.isEnabled = disponible
        holder.btnEditarReporte.isEnabled = disponible

        // ================= EDITAR REPORTE =================

        holder.btnEditarReporte.setOnClickListener {

            val intent = Intent(
                contexto,
                ActivityRegistroReporte::class.java
            )

            intent.putExtra("modoEdicion", true)
            intent.putExtra("reporteId", reporte.id)

            contexto.startActivity(intent)
        }

        // ================= CAMBIAR ESTADO =================

        holder.btnCambiarEstado.setOnClickListener {

            mostrarDialogoEstado(holder, reporte)
        }

        // ================= IMAGEN DE LA MASCOTA =================

        if (reporte.imagenesUrl.isNotEmpty()) {

            val primeraImagenUrl =
                reporte.imagenesUrl.first()

            Glide.with(contexto)
                .load(primeraImagenUrl)
                .centerCrop()
                .placeholder(R.drawable.perrito)
                .error(R.drawable.perrito)
                .into(holder.imgMascota)

        } else {

            Glide.with(contexto)
                .clear(holder.imgMascota)

            holder.imgMascota.setImageResource(
                R.drawable.perrito
            )
        }
    }

    // ================= MOSTRAR ESTADO =================

    private fun mostrarEstado(
        holder: HistorialViewHolder,
        estado: String
    ) {

        holder.txtEstado.text = estado.uppercase()

        val color = when (estado.trim().lowercase()) {

            "encontrado" -> Color.parseColor("#4CAF50")

            "visto" -> Color.parseColor("#0099FF")

            "perdido" -> Color.parseColor("#C62828")

            else -> Color.parseColor("#675443")
        }

        holder.txtEstado.setTextColor(color)
    }

    // ================= SELECCIONAR ESTADO =================

    private fun mostrarDialogoEstado(
        holder: HistorialViewHolder,
        reporte: Reporte
    ) {

        if (reporte.id in reportesEnActualizacion) {
            return
        }

        val contexto = holder.itemView.context

        val opciones = arrayOf(
            "Perdido",
            "Visto",
            "Encontrado"
        )

        var opcionSeleccionada = opciones.indexOfFirst {
            it.equals(
                reporte.estadoMascota,
                ignoreCase = true
            )
        }

        val dialogo = AlertDialog.Builder(contexto)

            .setTitle("Cambiar estado")

            .setSingleChoiceItems(
                opciones,
                opcionSeleccionada
            ) { dialog, posicion ->

                opcionSeleccionada = posicion

                (dialog as AlertDialog)
                    .getButton(AlertDialog.BUTTON_POSITIVE)
                    .isEnabled = true
            }

            .setNegativeButton("Cancelar", null)

            .setPositiveButton("Continuar") { _, _ ->

                if (opcionSeleccionada in opciones.indices) {

                    val nuevoEstado =
                        opciones[opcionSeleccionada]

                    if (!nuevoEstado.equals(
                            reporte.estadoMascota,
                            ignoreCase = true
                        )
                    ) {

                        confirmarCambioEstado(
                            holder,
                            reporte,
                            nuevoEstado
                        )
                    }
                }
            }

            .create()

        dialogo.show()

        dialogo.getButton(
            AlertDialog.BUTTON_POSITIVE
        ).isEnabled = opcionSeleccionada >= 0
    }

    // ================= CONFIRMAR CAMBIO =================

    private fun confirmarCambioEstado(
        holder: HistorialViewHolder,
        reporte: Reporte,
        nuevoEstado: String
    ) {

        val contexto = holder.itemView.context

        AlertDialog.Builder(contexto)

            .setTitle("Confirmar cambio")

            .setMessage(
                "¿Deseas cambiar el estado de " +
                        "${reporte.nombreMascota} a $nuevoEstado?"
            )

            .setNegativeButton("Cancelar", null)

            .setPositiveButton("Confirmar") { _, _ ->

                actualizarEstado(
                    contexto,
                    reporte,
                    nuevoEstado
                )
            }

            .show()
    }

    // ================= ACTUALIZAR EN FIREBASE =================

    private fun actualizarEstado(
        contexto: android.content.Context,
        reporte: Reporte,
        nuevoEstado: String
    ) {

        if (!reportesEnActualizacion.add(reporte.id)) {
            return
        }

        notificarCambio(reporte.id)

        repository.actualizarReporte(

            reporteId = reporte.id,

            datos = mapOf(
                "estadoMascota" to nuevoEstado
            ),

            onSuccess = {

                // Actualizar la lista interna del adaptador

                listaReportes = listaReportes.map {

                    if (it.id == reporte.id) {

                        it.copy(
                            estadoMascota = nuevoEstado
                        )

                    } else {
                        it
                    }
                }

                reportesEnActualizacion.remove(reporte.id)

                // Actualizar la tarjeta correspondiente

                notificarCambio(reporte.id)

                Toast.makeText(
                    contexto,
                    "Estado actualizado correctamente",
                    Toast.LENGTH_SHORT
                ).show()
            },

            onError = { excepcion ->

                reportesEnActualizacion.remove(reporte.id)

                notificarCambio(reporte.id)

                Toast.makeText(
                    contexto,
                    "Error al actualizar: ${excepcion.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    // ================= ACTUALIZAR TARJETA =================

    private fun notificarCambio(reporteId: String) {

        val posicion = listaReportes.indexOfFirst {
            it.id == reporteId
        }

        if (posicion >= 0) {
            notifyItemChanged(posicion)
        }
    }

    // ================= CANTIDAD DE REPORTES =================

    override fun getItemCount(): Int =
        listaReportes.size

    // ================= ACTUALIZAR LISTA =================

    fun actualizarLista(nuevaLista: List<Reporte>) {

        listaReportes = nuevaLista

        notifyDataSetChanged()
    }
}
