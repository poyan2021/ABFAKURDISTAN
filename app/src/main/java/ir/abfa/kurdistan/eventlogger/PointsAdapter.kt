package ir.abfa.kurdistan.eventlogger

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import ir.abfa.kurdistan.eventlogger.databinding.ItemPointBinding
import java.util.Locale

class PointsAdapter(
    private val items: List<PipePoint>,
    private val onDeleteClicked: (Int) -> Unit
) : RecyclerView.Adapter<PointsAdapter.PointViewHolder>() {

    class PointViewHolder(val binding: ItemPointBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PointViewHolder {
        val binding = ItemPointBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PointViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: PointViewHolder, position: Int) {
        val context = holder.itemView.context
        val point = items[position]

        holder.binding.tvItemTitle.text = context.getString(
            R.string.item_fmt,
            position + 1,
            point.material,
            point.size
        )
        holder.binding.tvItemCoords.text = context.getString(
            R.string.item_coords_fmt,
            String.format(Locale.US, "%.2f", point.easting),
            String.format(Locale.US, "%.2f", point.northing)
        )
        holder.binding.tvItemRecorder.text = context.getString(
            R.string.item_recorder_fmt,
            point.recorder,
            JalaliDate.format(point.timestamp)
        )
        holder.binding.btnDeleteItem.setOnClickListener {
            val index = holder.bindingAdapterPosition
            if (index != RecyclerView.NO_POSITION) onDeleteClicked(index)
        }
    }
}
