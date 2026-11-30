package mx.edu.uth.dam1pr.adapters;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

import androidx.recyclerview.widget.RecyclerView;

import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import mx.edu.uth.dam1pr.R;
import mx.edu.uth.dam1pr.dto.Trayecto;

public class TrayectoAdapter extends RecyclerView.Adapter<TrayectoAdapter.TrayectoViewHolder> {

    public interface OnTrayectoClickListener {
        void OnTrayectoClick(Trayecto trayecto);
    }

    private final OnTrayectoClickListener listener;
    private final List<Trayecto> todos;
    private final List<Trayecto> trayectos;

    public TrayectoAdapter(List<Trayecto> trayectos, OnTrayectoClickListener listener) {
        this.todos = trayectos != null ? new ArrayList<>(trayectos) : new ArrayList<>();
        this.trayectos = new ArrayList<>(this.todos);
        this.listener = listener;
    }

    @SuppressLint("NotifyDataSetChanged")
    public int filtrar(String texto) {
        String q = texto == null ? "" : texto.trim().toLowerCase(Locale.getDefault());
        trayectos.clear();
        for (Trayecto t : todos) {
            String nombre = t.getNombre() != null ? t.getNombre().toLowerCase(Locale.getDefault()) : "";
            String fecha = t.getFecha_creacion() != null ? t.getFecha_creacion().toLowerCase(Locale.getDefault()) : "";
            if (q.isEmpty() || nombre.contains(q) || fecha.contains(q)) {
                trayectos.add(t);
            }
        }
        notifyDataSetChanged();
        return trayectos.size();
    }

    @NonNull
    @Override
    public TrayectoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vista = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.activity_item_trayecto, parent, false);
        return new TrayectoViewHolder(vista);
    }

    @Override
    public void onBindViewHolder(@NonNull TrayectoViewHolder holder, int position) {
        Trayecto trayecto = trayectos.get(position);
        holder.tvNombre.setText(trayecto.getNombre());
        holder.tvDetalle.setText(trayecto.getPuntos() + " puntos");
        holder.tvFecha.setText(formatearFecha(trayecto.getFecha_creacion()));
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.OnTrayectoClick(trayecto);
            }
        });
    }

    @Override
    public int getItemCount() {
        return trayectos != null ? trayectos.size() : 0;
    }

    public static class TrayectoViewHolder extends RecyclerView.ViewHolder {
        TextView tvNombre;
        TextView tvDetalle;
        TextView tvFecha;


        public TrayectoViewHolder(@NonNull View itemView) {
            super(itemView);
            tvNombre = itemView.findViewById(R.id.tvNombre);
            tvDetalle = itemView.findViewById(R.id.tvDetalle);
            tvFecha = itemView.findViewById(R.id.tvFecha);
        }
    }
    private String formatearFecha(String fecha) {
        if (fecha == null || fecha.trim().isEmpty()) return "Sin fecha";
        String[] formatosEntrada = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd"};
        for (String f : formatosEntrada) {
            try {
                Date d = new SimpleDateFormat(f, Locale.getDefault()).parse(fecha.trim());
                String salida = f.equals("yyyy-MM-dd") ? "dd/MM/yyyy" : "dd/MM/yyyy HH:mm";
                return new SimpleDateFormat(salida, Locale.getDefault()).format(d);
            } catch (ParseException ignored) { }
        }
        return fecha;
    }
}