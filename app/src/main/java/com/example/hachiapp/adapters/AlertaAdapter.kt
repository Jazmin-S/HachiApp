package com.example.hachiapp.Adapter

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import com.example.hachiapp.Model.Alerta
import com.example.hachiapp.R
import com.example.hachiapp.adapters.FotoNotificacion
import java.text.SimpleDateFormat
import java.util.Locale

class AlertaAdapter(
    private val lista: MutableList<Alerta>,
    private val onClick: (Alerta) -> Unit
) : RecyclerView.Adapter<AlertaAdapter.ViewHolder>() {

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val titulo = itemView.findViewById<TextView>(R.id.txtTitulo)
        val descripcion = itemView.findViewById<TextView>(R.id.txtDescripcion)
        val icono = itemView.findViewById<ImageView>(R.id.imgTipo)
        val fecha = itemView.findViewById<TextView>(R.id.txtFechaAlerta)
        val puntoRojo = itemView.findViewById<View>(R.id.puntoRojo)
        val tarjeta = itemView.findViewById<CardView>(R.id.cardAlerta)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val vista = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_alerta, parent, false)
        return ViewHolder(vista)
    }

    override fun getItemCount() = lista.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val alerta = lista[position]
        holder.titulo.text = alerta.titulo
        holder.descripcion.text = alerta.descripcion
        holder.fecha.text = alerta.fecha?.toDate()?.let {
            SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault()).format(it)
        }.orEmpty()

        val icono = when (alerta.tipo) {
            "mensaje" -> R.drawable.mensaje
            "reporte" -> R.drawable.reportar
            "avistamiento" -> R.drawable.mapa
            "actualizacion" -> R.drawable.actualizaciones
            else -> R.drawable.alerta
        }

        FotoNotificacion.cargar(holder.icono, alerta.reporteId, icono, alerta.avistamientoId)

        holder.puntoRojo.visibility = if (alerta.leida) View.INVISIBLE else View.VISIBLE
        holder.tarjeta.setCardBackgroundColor(
            Color.parseColor(if (alerta.leida) "#FFFFFF" else "#FFF2E2")
        )

        holder.itemView.setOnClickListener { onClick(alerta) }
    }
}
