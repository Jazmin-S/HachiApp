package com.example.hachiapp.adapters

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.ImageView
import androidx.cardview.widget.CardView
import com.example.hachiapp.BD.LecturasHachi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.recyclerview.widget.RecyclerView
import com.example.hachiapp.R
import com.example.hachiapp.models.Conversacion
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ConversacionAdapter(
    private val lista: MutableList<Conversacion>,
    private val onClick: (Conversacion) -> Unit
) : RecyclerView.Adapter<ConversacionAdapter.ViewHolder>() {

    // UID del usuario actual para identificar si el mensaje es mío o recibido
    private val uidActual = FirebaseAuth.getInstance().currentUser?.uid

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNombre: TextView = view.findViewById(R.id.txtNombre)
        val tvUltimoMensaje: TextView = view.findViewById(R.id.txtUltimoMensaje)
        val imagen: ImageView = view.findViewById(R.id.imgConversacion)
        val puntoRojo: View = view.findViewById(R.id.puntoRojoMensaje)
        val fecha: TextView = view.findViewById(R.id.txtFechaConversacion)
        val tarjeta: CardView = view.findViewById(R.id.cardConversacion)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_conversacion, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val conv = lista[position]

        holder.tvNombre.text = "Chat sobre ${conv.nombreMascota}"
        holder.tvUltimoMensaje.text = if (conv.ultimoRemitenteId == uidActual)
            "Tú: ${conv.ultimoMensaje}" else conv.ultimoMensaje

        val sinLeer = conv.idsMensajesRecibidos.any { id ->
            !LecturasHachi.estaLeida(holder.itemView.context, "mensaje", id)
        }

        holder.tvUltimoMensaje.setTypeface(null, if (sinLeer) Typeface.BOLD else Typeface.NORMAL)
        holder.tvUltimoMensaje.setTextColor(Color.parseColor(if (sinLeer) "#2D1A00" else "#675443"))
        holder.puntoRojo.visibility = if (sinLeer) View.VISIBLE else View.INVISIBLE
        holder.tarjeta.setCardBackgroundColor(Color.parseColor(if (sinLeer) "#FFF2E2" else "#FFFFFF"))
        holder.fecha.text = if (conv.fecha > 0L)
            SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault()).format(Date(conv.fecha))
        else ""

        FotoNotificacion.cargar(holder.imagen, conv.reporteId, R.drawable.perfil)

        // Abrir conversación al tocar item
        holder.itemView.setOnClickListener { onClick(conv) }

        // 🔥 Eliminar conversación con confirmación
        holder.itemView.setOnLongClickListener {
            AlertDialog.Builder(holder.itemView.context)
                .setTitle("Eliminar conversación")
                .setMessage("¿Deseas eliminar esta conversación con el dueño de ${conv.nombreMascota}?")
                .setPositiveButton("Eliminar") { _, _ ->
                    eliminarConversacion(conv)
                }
                .setNegativeButton("Cancelar", null)
                .show()
            true
        }
    }

    override fun getItemCount() = lista.size

    // 🔥 Elimina mensajes de Firestore relacionados a esta conversación
    private fun eliminarConversacion(conv: Conversacion) {
        val db = FirebaseFirestore.getInstance()

        db.collection("mensajes")
            .whereEqualTo("reporteId", conv.reporteId)
            .get()
            .addOnSuccessListener { docs ->

                val batch = db.batch()

                for (doc in docs) {
                    val rem = doc.getString("remitenteId") ?: ""
                    val des = doc.getString("destinatarioId") ?: ""

                    // Solo borra mensajes de esta conversación específica
                    if ((rem == uidActual && des == conv.otroUsuarioId) ||
                        (des == uidActual && rem == conv.otroUsuarioId)) {
                        batch.delete(doc.reference)
                    }
                }

                batch.commit()
            }
    }
}