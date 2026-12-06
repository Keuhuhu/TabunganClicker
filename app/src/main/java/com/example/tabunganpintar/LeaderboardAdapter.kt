package com.example.tabunganpintar

import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.tabunganpintar.online.LeaderboardEntry

/** One line of the online board as shown: its place, the entry, and whether it is the signed-in account's row. */
internal data class LeaderboardRow(val rank: Int, val entry: LeaderboardEntry, val mine: Boolean)

/**
 * The Rekor Online board: rows fetched from the REST API with Retrofit, shown in a RecyclerView. Each row
 * looks like the other high-score tables on the Rekor tab. When the list is refreshed, expanded, or the
 * account changes, DiffUtil rebinds only the rows that changed.
 */
internal class LeaderboardAdapter : ListAdapter<LeaderboardRow, LeaderboardAdapter.RowHolder>(DIFF) {

    class RowHolder(private val views: TableRowViews) : RecyclerView.ViewHolder(views.root) {
        fun bind(row: LeaderboardRow) {
            val context = itemView.context
            val rank = context.getString(R.string.online_rank_label, row.rank, row.entry.nickname)
            views.label.text = if (row.mine) context.getString(R.string.online_you_suffix, rank) else rank
            views.value.text = formatMoney(row.entry.totalEarned)
            // Every field is set on each bind: a recycled holder may come from another row.
            views.value.setTextColor(context.getColor(if (row.mine) R.color.cyan else R.color.gold))
            views.setStripe(row.rank - 1)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowHolder {
        val views = makeTableRow(parent.context)
        // Full width: LinearLayoutManager's default layout params would wrap the row's content.
        views.root.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        return RowHolder(views)
    }

    override fun onBindViewHolder(holder: RowHolder, position: Int) = holder.bind(getItem(position))

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<LeaderboardRow>() {
            override fun areItemsTheSame(oldItem: LeaderboardRow, newItem: LeaderboardRow) =
                oldItem.entry.userId == newItem.entry.userId

            override fun areContentsTheSame(oldItem: LeaderboardRow, newItem: LeaderboardRow) = oldItem == newItem
        }
    }
}
