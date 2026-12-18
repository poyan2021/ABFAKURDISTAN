package ir.abfa.kurdistan.eventlogger

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import ir.abfa.kurdistan.eventlogger.databinding.ActivityPointsBinding

/** Shows every recorded point, allows deleting them and exporting the Excel file. */
class PointsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPointsBinding
    private lateinit var repository: PointsRepository
    private lateinit var adapter: PointsAdapter

    private val points = mutableListOf<PipePoint>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPointsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repository = PointsRepository(this)
        points.addAll(repository.load())

        adapter = PointsAdapter(points) { index -> confirmDeleteOne(index) }
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        binding.btnExportList.setOnClickListener { exportAndShare() }
        binding.btnDeleteAll.setOnClickListener { confirmDeleteAll() }

        updateEmptyState()
    }

    private fun confirmDeleteOne(index: Int) {
        if (index !in points.indices) return
        MaterialAlertDialogBuilder(this)
            .setMessage(R.string.confirm_delete_one)
            .setPositiveButton(R.string.yes) { _, _ ->
                points.removeAt(index)
                repository.save(points)
                adapter.notifyDataSetChanged()
                updateEmptyState()
            }
            .setNegativeButton(R.string.no, null)
            .show()
    }

    private fun confirmDeleteAll() {
        if (points.isEmpty()) {
            toast(getString(R.string.msg_no_points))
            return
        }
        MaterialAlertDialogBuilder(this)
            .setMessage(R.string.confirm_delete_all)
            .setPositiveButton(R.string.yes) { _, _ ->
                points.clear()
                repository.save(points)
                adapter.notifyDataSetChanged()
                updateEmptyState()
            }
            .setNegativeButton(R.string.no, null)
            .show()
    }

    private fun exportAndShare() {
        if (points.isEmpty()) {
            toast(getString(R.string.msg_no_points))
            return
        }
        try {
            val file = ExcelExporter.export(this, points)
            toast(getString(R.string.msg_export_ok_fmt, points.size))
            MainActivity.shareExcel(this, file, points.size)
        } catch (e: Exception) {
            toast(getString(R.string.msg_export_error_fmt, e.message ?: e.javaClass.simpleName))
        }
    }

    private fun updateEmptyState() {
        val empty = points.isEmpty()
        binding.tvEmpty.visibility = if (empty) View.VISIBLE else View.GONE
        binding.recycler.visibility = if (empty) View.GONE else View.VISIBLE
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
