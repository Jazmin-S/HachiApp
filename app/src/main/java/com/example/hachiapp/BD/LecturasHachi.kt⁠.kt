package com.example.hachiapp.BD

import android.content.Context
import com.google.firebase.auth.FirebaseAuth

object LecturasHachi {

    private fun preferencias(contexto: Context) =
        contexto.getSharedPreferences("lecturas_hachi", Context.MODE_PRIVATE)

    private fun clave(tipo: String, id: String): String? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        if (id.isBlank()) return null
        return "$uid:$tipo:$id"
    }

    fun estaLeida(contexto: Context, tipo: String, id: String): Boolean {
        val clave = clave(tipo, id) ?: return false
        return preferencias(contexto).getBoolean(clave, false)
    }

    fun marcarLeida(contexto: Context, tipo: String, id: String) {
        val clave = clave(tipo, id) ?: return
        preferencias(contexto).edit().putBoolean(clave, true).apply()
    }
}