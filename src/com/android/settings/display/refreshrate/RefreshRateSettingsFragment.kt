/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display.refreshrate

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.settings.SettingsEnums
import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.database.ContentObserver
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Layout
import android.text.StaticLayout
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.animation.PathInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.android.settings.R
import com.android.settings.core.InstrumentedFragment
import com.android.settingslib.widget.theme.R as ThemeR

/**
 * Refresh rate of the built-in display: the rate the screen runs at now with its recent history,
 * a Fixed / Adaptive switch and the modes of the selected kind.
 */
class RefreshRateSettingsFragment : InstrumentedFragment() {

    private lateinit var modes: RefreshRateModes
    private lateinit var monitor: RefreshRateMonitor
    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())
    private val samples = ArrayDeque<Int>()
    private val easing = PathInterpolator(0.2f, 0.8f, 0.2f, 1f)

    // The dot, the bars and the number move all the time; at rest they do so at the lowest rate
    // of the mode, so the number shows what the display does when nobody touches it.
    private val rest = RefreshRateRest { rate ->
        root?.let { RefreshRateViews.requestWindowFrameRate(it, rate) }
    }

    private var mode = RefreshRateMode(0, 0)
    private var showFixed = false
    private var shownRate = 0
    private var resumed = false

    private var root: View? = null
    private lateinit var rateValue: TextView
    private lateinit var rateUnit: TextView
    private lateinit var chip: TextView
    private lateinit var status: TextView
    private lateinit var trail: RefreshRateTrailView
    private lateinit var history: RefreshRateHistoryView
    private lateinit var segmentFixed: View
    private lateinit var segmentAdaptive: View
    private lateinit var options: LinearLayout
    private val optionRows = mutableListOf<OptionRow>()
    private var touchPolling: View? = null
    private lateinit var touchStandard: View
    private lateinit var touchHigh: View

    private var cardColor = 0
    private var selectedCardColor = 0
    private var primaryColor = 0
    private var outlineColor = 0
    private var segmentColor = 0
    private var onSegmentColor = 0
    private var segmentTextColor = 0

    private val sampler =
        object : Runnable {
            override fun run() {
                addSample(monitor.read())
                handler.postDelayed(this, SAMPLE_INTERVAL_MS)
            }
        }

    private val settingsObserver =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                syncWithSettings()
            }
        }

    override fun getMetricsCategory() = SettingsEnums.DISPLAY

    override fun onAttach(context: Context) {
        super.onAttach(context)
        modes = RefreshRateModes.create(context)
        monitor = RefreshRateMonitor(context, ::onRateChanged)
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The entry is hidden on displays with one rate; a stale shortcut lands here.
        if (!modes.isSupported) activity?.finish()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        if (!modes.isSupported) return View(inflater.context)
        val view = inflater.inflate(R.layout.pe_refresh_rate_settings, container, false)
        root = view
        view.setOnApplyWindowInsetsListener { v, insets ->
            val bars =
                insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
            v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, bars.bottom)
            insets
        }
        val context = view.context
        cardColor = context.getColor(ThemeR.color.settingslib_materialColorSurfaceBright)
        primaryColor = context.getColor(ThemeR.color.settingslib_materialColorPrimary)
        outlineColor = context.getColor(ThemeR.color.settingslib_materialColorOutline)
        segmentColor = context.getColor(ThemeR.color.settingslib_materialColorSecondaryContainer)
        onSegmentColor =
            context.getColor(ThemeR.color.settingslib_materialColorOnSecondaryContainer)
        segmentTextColor = context.getColor(ThemeR.color.settingslib_materialColorOnSurfaceVariant)
        selectedCardColor = ColorUtils.blendARGB(cardColor, segmentColor, SELECTED_CARD_BLEND)
        val onSurface = context.getColor(ThemeR.color.settingslib_materialColorOnSurface)

        rateValue = view.requireViewById(R.id.pe_refresh_rate_value)
        rateUnit = view.requireViewById(R.id.pe_refresh_rate_unit)
        chip = view.requireViewById(R.id.pe_refresh_rate_chip)
        status = view.requireViewById(R.id.pe_refresh_rate_status)
        trail = view.requireViewById(R.id.pe_refresh_rate_trail)
        history = view.requireViewById(R.id.pe_refresh_rate_history)
        segmentFixed = view.requireViewById(R.id.pe_refresh_rate_segment_fixed)
        segmentAdaptive = view.requireViewById(R.id.pe_refresh_rate_segment_adaptive)
        options = view.requireViewById(R.id.pe_refresh_rate_options)

        trail.setColors(primaryColor, ColorUtils.blendARGB(cardColor, onSurface, TRACK_BLEND))
        history.setColors(
            cardColor,
            primaryColor,
            ColorUtils.blendARGB(cardColor, onSurface, EMPTY_BAR_BLEND),
        )

        view.requireViewById<TextView>(R.id.pe_refresh_rate_footer).text =
            getString(R.string.pe_refresh_rate_footer, modes.highest)
        segmentFixed.setOnClickListener { selectKind(fixed = true) }
        segmentAdaptive.setOnClickListener { selectKind(fixed = false) }
        if (TouchPollingRate.isSupported(context)) {
            val section = view.requireViewById<View>(R.id.pe_touch_polling)
            section.visibility = View.VISIBLE
            touchPolling = section
            touchStandard = view.requireViewById(R.id.pe_touch_polling_segment_standard)
            touchHigh = view.requireViewById(R.id.pe_touch_polling_segment_high)
            touchStandard.setOnClickListener { selectTouchPolling(high = false) }
            touchHigh.setOnClickListener { selectTouchPolling(high = true) }
            updateTouchPolling()
        }
        status.addOnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) reserveStatusHeight()
        }

        mode = modes.current()
        showFixed = mode.isFixed
        shownRate = 0
        monitor.read()
        updateAll()
        return view
    }

    override fun onResume() {
        super.onResume()
        if (root == null) return
        resumed = true
        val resolver = requireContext().contentResolver
        resolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.MIN_REFRESH_RATE),
            false,
            settingsObserver,
        )
        resolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.PEAK_REFRESH_RATE),
            false,
            settingsObserver,
        )
        syncWithSettings()
        updateTouchPolling()
        monitor.start()
        // Without animations the screen draws too seldom to keep a request: the system drops it
        // after 100 ms, and the rate would jump.
        if (ValueAnimator.areAnimatorsEnabled()) root?.let { rest.start(it) }
        trail.setRunning(true)
        handler.removeCallbacks(sampler)
        handler.post(sampler)
    }

    override fun onPause() {
        if (!resumed) {
            super.onPause()
            return
        }
        resumed = false
        handler.removeCallbacks(sampler)
        trail.setRunning(false)
        rest.stop()
        monitor.stop()
        requireContext().contentResolver.unregisterContentObserver(settingsObserver)
        super.onPause()
    }

    override fun onDestroyView() {
        root = null
        touchPolling = null
        optionRows.clear()
        super.onDestroyView()
    }

    private fun syncWithSettings() {
        if (root == null) return
        val current = modes.current()
        if (current == mode) return
        mode = current
        showFixed = current.isFixed
        updateAll()
    }

    private fun selectKind(fixed: Boolean) {
        if (fixed == showFixed && fixed == mode.isFixed) return
        showFixed = fixed
        val target = if (fixed) lastFixedMode() else lastAdaptiveMode()
        applyMode(target)
    }

    private fun applyMode(target: RefreshRateMode) {
        remember(target)
        if (target != mode) {
            mode = target
            modes.apply(target)
        }
        updateAll()
    }

    private fun updateAll() {
        updateSegments()
        rebuildOptions()
        updateHero()
        rest.lowest = mode.min
    }

    private fun onRateChanged(rate: Int) {
        if (root == null) return
        rest.onRateChanged(rate)
        updateHero()
    }

    private fun addSample(rate: Int) {
        if (rate <= 0) return
        samples.addLast(rate)
        while (samples.size > RefreshRateHistoryView.BARS) samples.removeFirst()
        history.setSamples(samples.toList(), modes.rates)
    }

    private fun updateHero() {
        val rate = monitor.rate.takeIf { it > 0 } ?: mode.max
        if (rate != shownRate) {
            val first = shownRate == 0
            shownRate = rate
            rateValue.text = rate.toString()
            rateValue.contentDescription = getString(R.string.pe_refresh_rate_value, rate)
            trail.rate = rate
            if (!first) popRate()
        }
        chip.text =
            if (mode.isFixed) getString(R.string.pe_refresh_rate_fixed)
            else getString(R.string.pe_refresh_rate_chip_adaptive, mode.min, mode.max)
        status.text = statusText(rate)
    }

    private fun statusText(rate: Int): String =
        when {
            mode.isFixed -> getString(R.string.pe_refresh_rate_status_fixed, mode.max)
            rate > mode.min -> getString(R.string.pe_refresh_rate_status_raised)
            else -> getString(R.string.pe_refresh_rate_status_lowered)
        }

    /** Keeps the status line as tall as its longest text, so a new rate never moves the page. */
    private fun reserveStatusHeight() {
        val width = status.width - status.paddingLeft - status.paddingRight
        if (width <= 0) return
        val texts =
            listOf(
                getString(R.string.pe_refresh_rate_status_raised),
                getString(R.string.pe_refresh_rate_status_lowered),
                getString(R.string.pe_refresh_rate_status_fixed, modes.highest),
            )
        val tallest =
            texts.maxOf { text ->
                StaticLayout.Builder.obtain(text, 0, text.length, status.paint, width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(status.lineSpacingExtra, status.lineSpacingMultiplier)
                    .setIncludePad(status.includeFontPadding)
                    .build()
                    .height
            }
        val minHeight = tallest + status.paddingTop + status.paddingBottom
        if (status.minHeight != minHeight) status.minHeight = minHeight
    }

    private fun popRate() {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        val shift = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 6f,
            resources.displayMetrics)
        rateValue.animate().cancel()
        rateValue.translationY = shift
        rateValue.scaleX = 0.94f
        rateValue.scaleY = 0.94f
        rateValue.alpha = 0.4f
        rateValue
            .animate()
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(POP_DURATION_MS)
            .setInterpolator(easing)
            .start()
    }

    private fun updateSegments() {
        bindSegment(segmentFixed, R.id.pe_refresh_rate_segment_fixed_check,
            R.id.pe_refresh_rate_segment_fixed_text, showFixed)
        bindSegment(segmentAdaptive, R.id.pe_refresh_rate_segment_adaptive_check,
            R.id.pe_refresh_rate_segment_adaptive_text, !showFixed)
    }

    private fun selectTouchPolling(high: Boolean) {
        if (high != TouchPollingRate.isHigh()) TouchPollingRate.setHigh(high)
        updateTouchPolling()
    }

    /** Shows the stored choice, also when it changed while the screen was away. */
    private fun updateTouchPolling() {
        if (touchPolling == null) return
        val high = TouchPollingRate.isHigh()
        bindSegment(touchStandard, R.id.pe_touch_polling_segment_standard_check,
            R.id.pe_touch_polling_segment_standard_text, !high)
        bindSegment(touchHigh, R.id.pe_touch_polling_segment_high_check,
            R.id.pe_touch_polling_segment_high_text, high)
    }

    private fun bindSegment(segment: View, checkId: Int, textId: Int, selected: Boolean) {
        segment.setBackgroundColor(if (selected) segmentColor else 0)
        segment.foreground = segmentRipple()
        segment.requireViewById<ImageView>(checkId).visibility =
            if (selected) View.VISIBLE else View.GONE
        segment.requireViewById<TextView>(textId)
            .setTextColor(if (selected) onSegmentColor else segmentTextColor)
        segment.isSelected = selected
        RefreshRateViews.setRadioSemantics(segment, selected)
    }

    private fun segmentRipple(): RippleDrawable {
        val highlight = resolveColor(android.R.attr.colorControlHighlight)
        return RippleDrawable(ColorStateList.valueOf(highlight), null, null)
    }

    private fun rebuildOptions() {
        val list = if (showFixed) modes.fixedModes else modes.adaptiveModes
        val inflater = LayoutInflater.from(options.context)
        if (optionRows.size != list.size || optionRows.map { it.mode } != list) {
            options.removeAllViews()
            optionRows.clear()
            list.forEachIndexed { index, option ->
                val view = inflater.inflate(R.layout.pe_refresh_rate_option, options, false)
                if (index > 0) {
                    (view.layoutParams as LinearLayout.LayoutParams).topMargin = dp(2f).toInt()
                }
                val row = OptionRow(option, view, cardBackground(index, list.size))
                view.background = row.ripple
                view.requireViewById<TextView>(R.id.pe_refresh_rate_option_title).text =
                    title(option)
                view.requireViewById<TextView>(R.id.pe_refresh_rate_option_summary).text =
                    summary(option)
                view.setOnClickListener { applyMode(option) }
                options.addView(view)
                optionRows += row
                row.bind(option == mode, animate = false)
            }
        } else {
            optionRows.forEach { it.bind(it.mode == mode, animate = true) }
        }
    }

    private fun title(option: RefreshRateMode) =
        if (option.isFixed) getString(R.string.pe_refresh_rate_value, option.max)
        else getString(R.string.pe_refresh_rate_range, option.min, option.max)

    private fun summary(option: RefreshRateMode): String =
        when {
            option.isFixed && option.max == modes.lowest ->
                getString(R.string.pe_refresh_rate_fixed_lowest)
            option.isFixed && option.max == modes.highest ->
                getString(R.string.pe_refresh_rate_fixed_highest)
            option.isFixed -> getString(R.string.pe_refresh_rate_fixed_middle)
            option.min == modes.lowest && option.max == modes.highest ->
                getString(R.string.pe_refresh_rate_adaptive_recommended, option.min, option.max)
            option.min == modes.lowest -> getString(R.string.pe_refresh_rate_adaptive_saver)
            option.max == modes.highest -> getString(R.string.pe_refresh_rate_adaptive_smooth)
            else -> getString(R.string.pe_refresh_rate_adaptive_other, option.min, option.max)
        }

    private fun cardBackground(index: Int, count: Int): GradientDrawable {
        val large = dp(24f)
        val small = dp(4f)
        val top = if (index == 0) large else small
        val bottom = if (index == count - 1) large else small
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom)
            setColor(cardColor)
        }
    }

    private fun lastFixedMode(): RefreshRateMode {
        val rate = prefs.getInt(KEY_FIXED, modes.highest)
        return modes.fixedModes.firstOrNull { it.max == rate } ?: modes.fixedModes.last()
    }

    private fun lastAdaptiveMode(): RefreshRateMode {
        val min = prefs.getInt(KEY_ADAPTIVE_MIN, modes.lowest)
        val max = prefs.getInt(KEY_ADAPTIVE_MAX, modes.highest)
        return modes.adaptiveModes.firstOrNull { it.min == min && it.max == max }
            ?: modes.adaptiveModes.first()
    }

    private fun remember(target: RefreshRateMode) {
        val editor = prefs.edit()
        if (target.isFixed) {
            editor.putInt(KEY_FIXED, target.max)
        } else {
            editor.putInt(KEY_ADAPTIVE_MIN, target.min).putInt(KEY_ADAPTIVE_MAX, target.max)
        }
        editor.apply()
    }

    private fun resolveColor(attr: Int): Int {
        val value = TypedValue()
        requireContext().theme.resolveAttribute(attr, value, true)
        return if (value.resourceId != 0) requireContext().getColor(value.resourceId)
        else value.data
    }

    private fun dp(value: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, resources.displayMetrics)

    /** A mode row: its card color follows the selection with a short fade. */
    private inner class OptionRow(
        val mode: RefreshRateMode,
        val view: View,
        private val card: GradientDrawable,
    ) {
        val ripple =
            RippleDrawable(
                ColorStateList.valueOf(resolveColor(android.R.attr.colorControlHighlight)),
                card,
                GradientDrawable().apply {
                    cornerRadii = card.cornerRadii
                    setColor(Color.WHITE)
                },
            )
        private val ring = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        private val dot = GradientDrawable().apply { shape = GradientDrawable.OVAL }
        private var color = cardColor
        private var animator: ValueAnimator? = null
        private var checked: Boolean? = null

        init {
            view.requireViewById<View>(R.id.pe_refresh_rate_option_ring).background = ring
            view.requireViewById<View>(R.id.pe_refresh_rate_option_dot).background = dot
        }

        fun bind(isChecked: Boolean, animate: Boolean) {
            if (checked == isChecked) return
            checked = isChecked
            ring.setStroke(dp(2f).toInt(), if (isChecked) primaryColor else outlineColor)
            dot.setColor(if (isChecked) primaryColor else 0)
            RefreshRateViews.setRadioSemantics(view, isChecked)
            val target = if (isChecked) selectedCardColor else cardColor
            animator?.cancel()
            if (animate && ValueAnimator.areAnimatorsEnabled()) {
                animator =
                    ValueAnimator.ofObject(ArgbEvaluator(), color, target).apply {
                        duration = CARD_FADE_MS
                        addUpdateListener {
                            color = it.animatedValue as Int
                            card.setColor(color)
                        }
                        start()
                    }
            } else {
                color = target
                card.setColor(target)
            }
        }
    }

    companion object {
        private const val PREFS = "pe_refresh_rate"
        private const val KEY_FIXED = "last_fixed"
        private const val KEY_ADAPTIVE_MIN = "last_adaptive_min"
        private const val KEY_ADAPTIVE_MAX = "last_adaptive_max"
        private const val SAMPLE_INTERVAL_MS = 450L
        private const val POP_DURATION_MS = 350L
        private const val CARD_FADE_MS = 250L
        private const val SELECTED_CARD_BLEND = 0.65f
        private const val TRACK_BLEND = 0.13f
        private const val EMPTY_BAR_BLEND = 0.05f
    }
}
