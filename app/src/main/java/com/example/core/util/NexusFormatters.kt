package com.example.core.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Shared thread-safe cached date, time, currency, and quantity formatters.
 * Eliminates repeated SimpleDateFormat/Calendar allocations across lists, charts, PDFs, and receipts.
 */
object NexusFormatters {

    private val dateTimeShortFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    }

    private val dateTimeFullFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    }

    private val dateTimeSecondsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.getDefault())
    }

    private val timeSecondsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault())
    }

    private val dateDotTimeFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM · hh:mm a", Locale.getDefault())
    }

    private val dateShortFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM", Locale.getDefault())
    }

    private val dateFullFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    }

    private val timeOnlyFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("hh:mm a", Locale.getDefault())
    }

    private val compactReceiptFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault())
    }

    private val dayOfWeekUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("EEE", Locale.US)
    }

    private val dayOfWeekDateUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("EEE d", Locale.US)
    }

    private val monthShortUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("MMM", Locale.US)
    }

    private val monthYearShortUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("MMM yy", Locale.US)
    }

    private val hourBucketUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("HH'h'", Locale.US)
    }

    private val dayMonthUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM", Locale.US)
    }

    private val orderDatePrefixUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("yyMMdd", Locale.US)
    }

    private val yearMonthUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM", Locale.US)
    }

    private val isoDateUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    private val fileStampUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US)
    }

    private val logTimestampUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    }

    private val kotTimeUsFmt: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM HH:mm", Locale.US)
    }

    private val calNow: ThreadLocal<Calendar> = ThreadLocal.withInitial { Calendar.getInstance() }
    private val calEntry: ThreadLocal<Calendar> = ThreadLocal.withInitial { Calendar.getInstance() }

    /** Format example: "27 Dec, 06:04 PM" */
    fun formatDateTimeShort(timeMs: Long): String =
        dateTimeShortFmt.get()!!.format(Date(timeMs))

    /** Format example: "27 Dec 2026, 06:04 PM" */
    fun formatDateTimeFull(timeMs: Long): String =
        dateTimeFullFmt.get()!!.format(Date(timeMs))

    /** Format example: "27 Dec 2026, 06:04:12 PM" */
    fun formatDateTimeSeconds(timeMs: Long): String =
        dateTimeSecondsFmt.get()!!.format(Date(timeMs))

    /** Format example: "27 Dec, 06:04:12 PM" */
    fun formatTimeSeconds(timeMs: Long): String =
        timeSecondsFmt.get()!!.format(Date(timeMs))

    /** Format example: "27 Dec · 06:04 PM" */
    fun formatDateDotTime(timeMs: Long): String =
        dateDotTimeFmt.get()!!.format(Date(timeMs))

    /** Format example: "27 Dec" */
    fun formatDateShort(timeMs: Long): String =
        dateShortFmt.get()!!.format(Date(timeMs))

    /** Format example: "27 Dec 2026" */
    fun formatDateFull(timeMs: Long): String =
        dateFullFmt.get()!!.format(Date(timeMs))

    /** Format example: "06:04 PM" */
    fun formatTimeOnly(timeMs: Long): String =
        timeOnlyFmt.get()!!.format(Date(timeMs))

    /** Format example: "27/12/26 18:04" (compact thermal receipts) */
    fun formatCompactReceiptDate(timeMs: Long): String =
        compactReceiptFmt.get()!!.format(Date(timeMs))

    /** Format example: "Sun" (Locale.US chart label) */
    fun formatDayOfWeek(timeMs: Long): String =
        dayOfWeekUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "Fri 1" (Locale.US collision-free weekly bucket label) */
    fun formatDayOfWeekDate(timeMs: Long): String =
        dayOfWeekDateUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "Dec" (Locale.US chart label) */
    fun formatMonthShort(timeMs: Long): String =
        monthShortUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "Jan 27" (Locale.US collision-free 12-month bucket label) */
    fun formatMonthYearShort(timeMs: Long): String =
        monthYearShortUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "18h" (Locale.US hourly analytics bucket) */
    fun formatHourBucket(timeMs: Long): String =
        hourBucketUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "27 Dec" (Locale.US analytics bucket) */
    fun formatDayMonthUs(timeMs: Long): String =
        dayMonthUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "261227" (Locale.US order sequence prefix) */
    fun formatOrderDatePrefix(timeMs: Long): String =
        orderDatePrefixUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "2026-12" (Locale.US billing cycle key) */
    fun formatYearMonth(timeMs: Long): String =
        yearMonthUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "2026-12-27" (Locale.US log filenames) */
    fun formatIsoDate(timeMs: Long): String =
        isoDateUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "2026-12-27_180412" (Locale.US export filenames) */
    fun formatFileStamp(timeMs: Long): String =
        fileStampUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "2026-12-27 18:04:12" (Locale.US diagnostic logs) */
    fun formatLogTimestamp(timeMs: Long): String =
        logTimestampUsFmt.get()!!.format(Date(timeMs))

    /** Format example: "27 Dec 18:04" (Locale.US kitchen ticket slip) */
    fun formatKotTime(timeMs: Long): String =
        kotTimeUsFmt.get()!!.format(Date(timeMs))

    /**
     * Human-friendly date divider label ("Today", "Yesterday", or "25 Dec 2026").
     */
    fun formatDateHeader(timeMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val now = calNow.get()!!.apply { timeInMillis = nowMs }
        val entry = calEntry.get()!!.apply { timeInMillis = timeMs }
        val nowYear = now.get(Calendar.YEAR)
        val nowDay = now.get(Calendar.DAY_OF_YEAR)
        val entryYear = entry.get(Calendar.YEAR)
        val entryDay = entry.get(Calendar.DAY_OF_YEAR)
        if (entryYear == nowYear && entryDay == nowDay) {
            return "Today"
        }
        now.add(Calendar.DAY_OF_YEAR, -1)
        if (entryYear == now.get(Calendar.YEAR) && entryDay == now.get(Calendar.DAY_OF_YEAR)) {
            return "Yesterday"
        }
        return formatDateFull(timeMs)
    }

    /** Integer local calendar day key (`year * 1000 + dayOfYear`) using a cached thread-local Calendar. */
    fun localDayKey(timeMs: Long): Int {
        val cal = calEntry.get()!!.apply { timeInMillis = timeMs }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    /**
     * Groups items by exact local calendar day (preventing cross-year collisions)
     * and formats each section header once ("Today", "Yesterday", or "25 Dec 2026").
     */
    fun <T> groupByDateHeader(
        items: List<T>,
        nowMs: Long = System.currentTimeMillis(),
        timestampSelector: (T) -> Long
    ): List<Pair<String, List<T>>> {
        if (items.isEmpty()) return emptyList()
        val cal = calEntry.get()!!
        val byDay = LinkedHashMap<Int, MutableList<T>>()
        for (item in items) {
            cal.timeInMillis = timestampSelector(item)
            val key = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
            byDay.getOrPut(key) { ArrayList() }.add(item)
        }
        return byDay.values.map { dayItems ->
            formatDateHeader(timestampSelector(dayItems.first()), nowMs) to dayItems
        }
    }

    /** Formats a monetary value with 2 decimal places and the currency symbol (e.g., "₹1250.00"). */
    fun formatMoney(symbol: String, value: Double): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val negative = safe < -0.0001
        val absVal = if (negative) -safe else safe
        val body = String.format(Locale.US, "%.2f", absVal)
        return if (negative) "-$symbol$body" else "$symbol$body"
    }

    /** Formats a rounded whole-unit monetary value (e.g., "₹1250"). */
    fun formatMoneyWhole(symbol: String, value: Double): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val negative = safe < -0.5
        val absVal = if (negative) -safe else safe
        val body = String.format(Locale.US, "%.0f", absVal)
        return if (negative) "-$symbol$body" else "$symbol$body"
    }

    /** Formats a thousands-grouped monetary value with 2 decimals (e.g., "₹1,250.00"). */
    fun formatMoneyGrouped(symbol: String, value: Double): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val negative = safe < -0.0001
        val absVal = if (negative) -safe else safe
        val body = String.format(Locale.US, "%,.2f", absVal)
        return if (negative) "-$symbol$body" else "$symbol$body"
    }

    /** Formats a thousands-grouped whole-unit monetary value (e.g., "₹1,250"). */
    fun formatMoneyGroupedWhole(symbol: String, value: Double): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val negative = safe < -0.5
        val absVal = if (negative) -safe else safe
        val body = String.format(Locale.US, "%,.0f", absVal)
        return if (negative) "-$symbol$body" else "$symbol$body"
    }

    /** Formats a numeric value to 0 fixed decimal places using Locale.US. */
    fun formatDecimal0(value: Double): String =
        String.format(Locale.US, "%.0f", if (value.isNaN() || value.isInfinite()) 0.0 else value)

    /** Formats a numeric value to 1 fixed decimal place using Locale.US. */
    fun formatDecimal1(value: Double): String =
        String.format(Locale.US, "%.1f", if (value.isNaN() || value.isInfinite()) 0.0 else value)

    /** Formats a numeric value to 2 fixed decimal places using Locale.US for input fields & QR payloads. */
    fun formatDecimal2(value: Double): String =
        String.format(Locale.US, "%.2f", if (value.isNaN() || value.isInfinite()) 0.0 else value)

    /** Trims trailing ".00" for whole quantities (e.g., 2.0 -> "2", 1.5 -> "1.50"). */
    fun formatQty(qty: Double): String {
        val safe = if (qty.isNaN() || qty.isInfinite()) 0.0 else qty
        return if (safe % 1.0 == 0.0 && kotlin.math.abs(safe) < Long.MAX_VALUE.toDouble()) {
            safe.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", safe)
        }
    }

    /** Trims trailing ".0" for whole quantities, otherwise 1 decimal (e.g., 2.0 -> "2", 1.5 -> "1.5"). */
    fun formatQty1(qty: Double): String {
        val safe = if (qty.isNaN() || qty.isInfinite()) 0.0 else qty
        return if (safe % 1.0 == 0.0 && kotlin.math.abs(safe) < Long.MAX_VALUE.toDouble()) {
            safe.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", safe)
        }
    }

    /**
     * Sanitizes user-typed or pasted decimal numeric text for currency, price, quantity, or weight fields.
     * - Strips whitespace, thousands commas, letters, and symbols (also rejecting Infinity/NaN).
     * - Allows at most one decimal point and caps decimal places at [maxDecimals].
     * - Caps integer digits at [maxIntDigits].
     * - Keeps optional single leading '-' only when [allowNegative] is true.
     */
    fun sanitizeDecimalInput(
        raw: String,
        maxDecimals: Int = 2,
        allowNegative: Boolean = false,
        maxIntDigits: Int = 10
    ): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var hasDot = false
        var intDigits = 0
        var decDigits = 0
        for (ch in raw) {
            when {
                ch == '-' && allowNegative && sb.isEmpty() -> sb.append('-')
                ch in '0'..'9' -> {
                    if (hasDot) {
                        if (decDigits < maxDecimals) {
                            sb.append(ch)
                            decDigits++
                        }
                    } else {
                        if (intDigits < maxIntDigits) {
                            sb.append(ch)
                            intDigits++
                        }
                    }
                }
                ch == '.' -> {
                    if (maxDecimals <= 0) break
                    if (!hasDot) {
                        sb.append('.')
                        hasDot = true
                    }
                }
            }
        }
        return sb.toString()
    }

    /**
     * Sanitizes user-typed or pasted whole-number text (e.g., loyalty points, PINs, counts).
     * Keeps ASCII digits only and caps length at [maxLength].
     */
    fun sanitizeIntegerInput(raw: String, maxLength: Int = 9): String {
        if (raw.isEmpty() || maxLength <= 0) return ""
        val sb = StringBuilder(minOf(raw.length, maxLength))
        for (ch in raw) {
            if (ch in '0'..'9') {
                sb.append(ch)
                if (sb.length >= maxLength) break
            }
        }
        return sb.toString()
    }
}

