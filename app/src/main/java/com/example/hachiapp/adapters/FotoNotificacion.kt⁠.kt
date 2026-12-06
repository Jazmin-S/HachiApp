package com.example.hachiapp.adapters

import android.widget.ImageView
import com.bumptech.glide.Glide
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte
import com.google.firebase.firestore.FirebaseFirestore

object FotoNotificacion {

    fun cargar(
        vista: ImageView,
        reporteId: String,
        icono: Int,
        avistamientoId: String = ""
    ) {
        // Identifica la solicitud actual para evitar imágenes cruzadas al reciclar tarjetas.
        val solicitud = Any()
        vista.setTag(R.id.tag_foto_notificacion, solicitud)
        Glide.with(vista).clear(vista)
        vista.setImageResource(icono)

        fun mostrar(url: String) {
            if (vista.getTag(R.id.tag_foto_notificacion) !== solicitud) return
            if (url.isNotBlank()) {
                Glide.with(vista).load(url).centerCrop()
                    .placeholder(icono).error(icono).into(vista)
            }
        }

        fun fotoAvistamiento() {
            if (avistamientoId.isBlank()) return
            FirebaseFirestore.getInstance().collection("avistamientos")
                .document(avistamientoId).get()
                .addOnSuccessListener { doc -> mostrar(doc.getString("imagenUrl") ?: "") }
        }

        if (reporteId.isBlank()) {
            fotoAvistamiento()
            return
        }

        FirebaseFirestore.getInstance().collection("reportes")
            .document(reporteId).get()
            .addOnSuccessListener { doc ->
                if (vista.getTag(R.id.tag_foto_notificacion) !== solicitud) return@addOnSuccessListener
                val url = doc.toObject(Reporte::class.java)?.imagenesUrl
                    ?.firstOrNull().orEmpty()
                if (url.isNotBlank()) mostrar(url) else fotoAvistamiento()
            }
            .addOnFailureListener { fotoAvistamiento() }
    }
}