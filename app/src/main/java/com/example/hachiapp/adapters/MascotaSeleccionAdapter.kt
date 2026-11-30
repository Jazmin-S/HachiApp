
package com.example.hachiapp.adapters

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import com.bumptech.glide.Glide
import com.example.hachiapp.R
import com.example.hachiapp.models.Reporte

class MascotaSeleccionAdapter(
    private val contexto: Context,
    private val mascotas: List<Reporte>
) : BaseAdapter() {

    override fun getCount(): Int {

        return mascotas.size
    }

    override fun getItem(position: Int): Reporte {

        return mascotas[position]
    }

    override fun getItemId(position: Int): Long {

        return position.toLong()
    }

    override fun getView(
        position: Int,
        convertView: View?,
        parent: ViewGroup
    ): View {

        val vista = convertView ?: LayoutInflater
            .from(contexto)
            .inflate(
                R.layout.item_seleccionar_mascota,
                parent,
                false
            )

        val mascota = mascotas[position]

        // ================= COMPONENTES =================

        val imagen = vista.findViewById<ImageView>(
            R.id.imgMascotaSeleccion
        )

        val nombre = vista.findViewById<TextView>(
            R.id.txtNombreSeleccion
        )

        val raza = vista.findViewById<TextView>(
            R.id.txtRazaSeleccion
        )

        val direccion = vista.findViewById<TextView>(
            R.id.txtDireccionSeleccion
        )

        val estado = vista.findViewById<TextView>(
            R.id.txtEstadoSeleccion
        )

        // ================= INFORMACIÓN =================

        nombre.text = mascota.nombreMascota.ifBlank {
            "Sin nombre"
        }

        raza.text = mascota.razaMascota.ifBlank {
            "Raza no especificada"
        }

        direccion.text = mascota.direccion.ifBlank {
            "Ubicación no especificada"
        }

        estado.text = mascota.estadoMascota

        // ================= FOTOGRAFÍA =================

        Glide.with(vista)
            .load(mascota.imagenesUrl.firstOrNull())
            .placeholder(R.drawable.images)
            .error(R.drawable.images)
            .fallback(R.drawable.images)
            .centerCrop()
            .into(imagen)

        // ================= COLORES DEL ESTADO =================

        val fondo = GradientDrawable()

        fondo.cornerRadius =
            8f * contexto.resources.displayMetrics.density

        when (mascota.estadoMascota.trim().lowercase()) {

            "perdido" -> {

                fondo.setColor(
                    Color.parseColor("#FBE7E7")
                )

                estado.setTextColor(
                    Color.parseColor("#C62828")
                )
            }

            "visto" -> {

                fondo.setColor(
                    Color.parseColor("#E3F2FD")
                )

                estado.setTextColor(
                    Color.parseColor("#1565C0")
                )
            }

            else -> {

                fondo.setColor(
                    Color.parseColor("#E4F3E5")
                )

                estado.setTextColor(
                    Color.parseColor("#2E7D32")
                )
            }
        }

        estado.background = fondo

        return vista
    }
}
