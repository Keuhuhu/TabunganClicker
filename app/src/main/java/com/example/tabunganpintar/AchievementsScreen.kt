package com.example.tabunganpintar

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.core.os.ConfigurationCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.tabunganpintar.data.AchievementEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

/**
 * Pencapaian (Praktek 13, studi kasus Kamus), opened from Rekor on the back stack.
 *
 * - Data: MainActivity inserts the catalog into Room and unlocks rows as the game reaches them; there is
 *   no form, because the game itself writes the table.
 * - Daftar: the RecyclerView shows AchievementDao.observeAll, a Flow that Room re-emits after every
 *   unlock, so a row turns gold by itself while this screen is open.
 * - Cari: a TextWatcher runs the suspend LIKE query on the titles as the player types; every new emission
 *   of the Flow runs the current search again.
 *
 * - Bentuk: DAFTAR or GRID (Teori 8), two icon keys in the toolbar. Only the LayoutManager and the row
 *   layout change; the adapter, its data and its binding stay the same. The choice is kept in
 *   SharedPreferences.
 *
 * Locked rows show the progress toward them from the running game. Achievements give no reward.
 */
class AchievementsFragment : Fragment() {

    private companion object {
        const val GRID_COLUMNS = 3
    }

    private var adapter: AchievementAdapter? = null
    private var recycler: RecyclerView? = null
    private var listButton: ImageButton? = null
    private var gridButton: ImageButton? = null
    private var searchField: EditText? = null
    private var emptyText: TextView? = null
    private var summaryText: TextView? = null
    private var allRows: List<AchievementEntity> = emptyList()
    /** False until Room's first emission, so "no match" does not flash while it loads. */
    private var loaded = false
    private var searchJob: Job? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_achievements, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        view.background = PixelPatternDrawable(context)
        addTitle(view.findViewById(R.id.achievementsTitle), context, getString(R.string.ach_title),
            getString(R.string.ach_subtitle), Sprites.STAR)

        // Toolbar aksi (Praktek 2): ImageButtons with pixel icons; descriptions come from the layout.
        view.findViewById<ImageButton>(R.id.btnAchievementsBack).apply {
            stylePixelIconButton()
            setOnClickListener {
                animateButtonPress(context, it)
                parentFragmentManager.popBackStack()
            }
        }
        summaryText = view.findViewById(R.id.tvAchievementsSummary)

        searchField = view.findViewById<EditText>(R.id.etAchievementSearch).apply {
            stylePixelField()
            doAfterTextChanged { showRows() }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) hideKeyboard()
                actionId == EditorInfo.IME_ACTION_SEARCH
            }
        }
        emptyText = view.findViewById<TextView>(R.id.tvAchievementsEmpty).apply {
            // A dimmed star over "nothing matches".
            setCompoundDrawablesRelativeWithIntrinsicBounds(
                null, PixelSpriteDrawable(context, Sprites.STAR, dim = 0.55f, sizePx = context.dp(32)), null, null
            )
            compoundDrawablePadding = context.dp(6)
        }

        adapter = AchievementAdapter(appLocale(context))
        recycler = view.findViewById<RecyclerView>(R.id.rvAchievements).apply {
            // Rows rise in one after another, like the Shop list, on opening and on a list/grid switch.
            if (motionEnabled(context)) {
                layoutAnimation = android.view.animation.LayoutAnimationController(
                    android.view.animation.AnimationUtils.loadAnimation(context, R.anim.row_enter),
                    0.08f
                )
            }
        }
        listButton = view.findViewById<ImageButton>(R.id.btnAchievementsList).apply {
            stylePixelIconButton()
            setOnClickListener {
                animateButtonPress(context, it)
                showAsGrid(false)
            }
        }
        gridButton = view.findViewById<ImageButton>(R.id.btnAchievementsGrid).apply {
            stylePixelIconButton()
            setOnClickListener {
                animateButtonPress(context, it)
                showAsGrid(true)
            }
        }
        showAsGrid(GamePreferences.achievementsGrid(context))

        // The list, from Room. Each unlock (and the language sync) also refreshes an active search.
        val numbers = NumberFormat.getIntegerInstance(appLocale(context))
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                host().achievements.observeAll().collect { rows ->
                    allRows = rows.filter { Achievements.find(it.id) != null }
                    loaded = true
                    summaryText?.text = getString(
                        R.string.ach_summary,
                        numbers.format(allRows.count { it.unlockedAtMillis != null }.toLong()),
                        numbers.format(Achievements.all.size.toLong())
                    )
                    showRows()
                }
            }
        }
        // Locked rows follow the running game.
        collectSnapshot { snapshot -> adapter?.snapshot = snapshot }
    }

    override fun onDestroyView() {
        searchJob?.cancel()
        loaded = false
        adapter = null
        recycler = null
        listButton = null
        gridButton = null
        searchField = null
        emptyText = null
        summaryText = null
        super.onDestroyView()
    }

    /**
     * Teori 8: a grid only needs another LayoutManager. Setting the same adapter again recycles every row,
     * so the cells are created anew with the grid (or list) layout, without notifyDataSetChanged.
     */
    private fun showAsGrid(grid: Boolean) {
        val context = context ?: return
        val list = recycler ?: return
        val rowAdapter = adapter ?: return
        GamePreferences.setAchievementsGrid(context, grid)
        rowAdapter.grid = grid
        list.layoutManager = if (grid) {
            GridLayoutManager(context, GRID_COLUMNS)
        } else {
            LinearLayoutManager(context)
        }
        list.adapter = rowAdapter
        if (list.layoutAnimation != null) list.scheduleLayoutAnimation()
        // The chosen form is the selected key (orange face, read as "selected" by TalkBack).
        listButton?.isSelected = !grid
        gridButton?.isSelected = grid
    }

    /** All achievements when the search is empty; otherwise the result of the LIKE query for the search text. */
    private fun showRows() {
        if (!loaded) return
        val query = searchField?.text?.toString()?.trim().orEmpty()
        searchJob?.cancel()
        if (query.isEmpty()) {
            render(allRows, query)
            return
        }
        val repository = host().achievements
        searchJob = viewLifecycleOwner.lifecycleScope.launch {
            render(repository.search(query).filter { Achievements.find(it.id) != null }, query)
        }
    }

    private fun render(rows: List<AchievementEntity>, query: String) {
        adapter?.submitList(rows)
        emptyText?.apply {
            text = getString(R.string.ach_no_match, query)
            visibility = if (rows.isEmpty() && query.isNotEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun hideKeyboard() {
        val view = view ?: return
        view.context.getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(view.windowToken, 0)
    }
}

internal fun appLocale(context: Context): Locale =
    ConfigurationCompat.getLocales(context.resources.configuration)[0] ?: Locale.getDefault()

/**
 * Rows of Pencapaian (ListAdapter + DiffUtil, like the Kamus adapter). Unlocked rows are gold with their
 * unlock time; locked rows are dimmed and show the progress from the running game. When only the game
 * changes, rows rebind just their progress through a payload.
 */
internal class AchievementAdapter(locale: Locale) :
    ListAdapter<AchievementEntity, AchievementAdapter.Holder>(DIFF) {

    private val numbers = NumberFormat.getIntegerInstance(locale)
    private val dates = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
    private val shortDates = DateFormat.getDateInstance(DateFormat.SHORT, locale)
    /** Unlocked ids whose badge already popped on this screen. */
    private val greeted = mutableSetOf<String>()

    /** GRID cells (item_achievement_grid.xml) instead of list rows; set before the adapter is attached. */
    var grid = false

    var snapshot: GameSnapshot? = null
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount, PAYLOAD_PROGRESS)
        }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val badge: PixelSpriteView = view.findViewById(R.id.achievementBadge)
        val title: TextView = view.findViewById(R.id.tvAchievementTitle)
        val status: TextView = view.findViewById(R.id.tvAchievementStatus)
        /** Only list rows show what the achievement asks for. */
        val description: TextView? = view.findViewById(R.id.tvAchievementDescription)
        val detail: TextView = view.findViewById(R.id.tvAchievementDetail)
        val meter: PixelMeterView = view.findViewById(R.id.achievementMeter)
    }

    override fun getItemViewType(position: Int): Int = if (grid) VIEW_GRID else VIEW_LIST

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val layout = if (viewType == VIEW_GRID) R.layout.item_achievement_grid else R.layout.item_achievement
        val view = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        view.background = panelFrame(parent.context)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val spec = Achievements.find(row.id) ?: return
        val context = holder.itemView.context
        val unlocked = row.unlockedAtMillis != null
        holder.title.text = row.title
        holder.title.setTextColor(context.getColor(if (unlocked) R.color.ink else R.color.muted))
        holder.description?.text = context.getString(spec.descriptionRes)
        holder.status.text = context.getString(if (unlocked) R.string.ach_status_unlocked else R.string.ach_status_locked)
        holder.status.setTextColor(context.getColor(if (unlocked) R.color.gold else R.color.muted))
        holder.badge.sprite = if (unlocked) spec.sprite else Sprites.LOCK
        holder.badge.dim = if (unlocked) 0f else 0.5f
        // An unlocked badge pops once per screen, just after its row has risen in.
        if (unlocked && greeted.add(row.id) && motionEnabled(context)) {
            val badge = holder.badge
            badge.postDelayed({ if (badge.isAttachedToWindow) popView(badge, 1.3f, 110, 220) }, 220L + position * 40L)
        }
        bindProgress(holder, row, spec)
    }

    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty() && payloads.all { it == PAYLOAD_PROGRESS }) {
            val row = getItem(position)
            Achievements.find(row.id)?.let { bindProgress(holder, row, it) }
        } else {
            onBindViewHolder(holder, position)
        }
    }

    private fun bindProgress(holder: Holder, row: AchievementEntity, spec: AchievementSpec) {
        val context = holder.itemView.context
        val unlockedAt = row.unlockedAtMillis
        val current = snapshot
        when {
            unlockedAt != null -> {
                holder.detail.text = if (holder.description == null) {
                    shortDates.format(Date(unlockedAt))
                } else {
                    context.getString(R.string.ach_unlocked_at, dates.format(Date(unlockedAt)))
                }
                holder.detail.setTextColor(context.getColor(R.color.gold))
                holder.meter.visibility = View.GONE
            }
            spec.eventOnly || current == null -> {
                holder.detail.text = if (spec.eventOnly) context.getString(R.string.ach_event_hint) else ""
                holder.detail.setTextColor(context.getColor(R.color.muted))
                holder.meter.visibility = View.GONE
            }
            else -> {
                val value = spec.progress(current).coerceIn(0L, spec.target)
                val compact = holder.description == null
                holder.detail.text = context.getString(
                    R.string.ach_progress,
                    format(spec, value, compact),
                    format(spec, spec.target, compact)
                )
                holder.detail.setTextColor(context.getColor(R.color.muted))
                holder.meter.visibility = View.VISIBLE
                holder.meter.color = context.getColor(R.color.gold)
                holder.meter.fraction = if (spec.target <= 0) 1f else (value.toDouble() / spec.target).toFloat()
            }
        }
    }

    /** Rupiah or a count; [compact] (grid cells) shortens Rupiah to fit a column. */
    private fun format(spec: AchievementSpec, value: Long, compact: Boolean): String = when {
        !spec.money -> numbers.format(value)
        compact -> formatCompactMoney(value)
        else -> formatMoney(value)
    }

    private companion object {
        const val PAYLOAD_PROGRESS = "progress"
        const val VIEW_LIST = 0
        const val VIEW_GRID = 1

        val DIFF = object : DiffUtil.ItemCallback<AchievementEntity>() {
            override fun areItemsTheSame(oldItem: AchievementEntity, newItem: AchievementEntity) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: AchievementEntity, newItem: AchievementEntity) = oldItem == newItem
        }
    }
}
