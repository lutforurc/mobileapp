package com.example.cashbookbd.ui.reports

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import com.example.cashbookbd.ui.theme.asStripe
import androidx.compose.material3.LocalContentColor
import com.example.cashbookbd.ui.theme.asGridLine
import com.example.cashbookbd.ui.theme.appColors
import com.example.cashbookbd.ui.theme.AppFontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.MaterialTheme
import com.example.cashbookbd.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.dp
import com.example.cashbookbd.ui.components.HighlightedText
import com.example.cashbookbd.ui.components.LoadingOverlay

/**
 * The single, shared table used by every report screen — a Compose port of the
 * web app's `<Table columns={...} data={...} />`. A report describes its
 * [columns] (header + how to [ReportColumn.render] each row into a cell) and
 * hands over its [data]; the template draws the flat header, the row hairlines,
 * a vertically-scrolling body, and any [footerRows] (totals) below it.
 *
 * A report screen is ONE lazy list: the filters go in `above`, the table's
 * column header sticks under them, and only the rows on screen are composed.
 * Never put a table of unbounded length inside a `verticalScroll` with
 * `scrollable = false` — that composes every row at once.
 *
 * Two layouts, chosen automatically from the column widths:
 *  - **Fixed** — every column is a [ReportColWidth.Fixed] width; the table is as
 *    wide as its columns and scrolls horizontally (ledger-style reports:
 *    Cash Book, Ledger, Trial Balance, Due List, Generic).
 *  - **Fluid** — columns use [ReportColWidth.Weight]; the table fills the width
 *    and does not scroll horizontally (statement reports: Profit & Loss,
 *    Balance Sheet).
 *
 * Cells are text or an arbitrary [ReportTableCell.Slot] (e.g. Due List's stacked
 * name/phone/address block). Totals go in [footerRows], whose cells can span
 * several columns via [ReportFooterCell.colSpan].
 */

/** Thickness of every grid line, kept explicit so footer col-spans stay aligned. */
private val GridLine = 1.dp

/** Compact cell padding (design C: 7 x 4 in the mockup; 6 keeps Bangla off the edge). */
private val CellPadH = 6.dp
private val CellPadV = 7.dp

/** How a column is sized. All-fixed → horizontal scroll; any weight → fills width. */
sealed interface ReportColWidth {
    data class Fixed(val dp: Dp) : ReportColWidth
    data class Weight(val weight: Float) : ReportColWidth
}

/** The content of a single cell (body or footer). */
sealed interface ReportTableCell {
    data class Text(
        val text: String,
        /** Overrides the column alignment when non-null. */
        val align: TextAlign? = null,
        val bold: Boolean = false,
        val color: Color = Color.Unspecified,
        val maxLines: Int = 1,
        /** Extra leading indent, added to the cell's normal start padding. */
        val startPadding: Dp = 0.dp,
        /** When set, the text is boxed in this highlight-rule border colour. */
        val highlight: Color? = null,
    ) : ReportTableCell

    /** An arbitrary composable cell (the template only supplies the column width). */
    data class Slot(val content: @Composable () -> Unit) : ReportTableCell

    /** A blank cell that still occupies its column, keeping the grid aligned. */
    data object Empty : ReportTableCell
}

/**
 * One column: its header text, width, default alignment, and a [render] that
 * turns a data row (with its index) into a [ReportTableCell] — the direct analog
 * of the web table's `render: (row, index) => ReactNode`.
 */
data class ReportColumn<T>(
    val header: String,
    val width: ReportColWidth,
    val align: TextAlign = TextAlign.Start,
    /** Header alignment; defaults to the column [align]. */
    val headerAlign: TextAlign = align,
    /**
     * The server's field name for this column's sort, when the column is
     * sortable (the web's `sortKey`). Null = the header is inert.
     */
    val sortKey: String? = null,
    val render: (row: T, index: Int) -> ReportTableCell,
)

/** A chosen server-side sort: a column's [ReportColumn.sortKey] and its direction. */
data class TableSortChoice(val key: String, val ascending: Boolean)

/** One cell of a footer/total row, optionally spanning [colSpan] columns. */
data class ReportFooterCell(
    val cell: ReportTableCell,
    val colSpan: Int = 1,
)

/**
 * A top-tier header cell for a two-row grouped header, spanning [span] columns
 * (e.g. "OPENING" over its Dr/Cr pair). A blank [label] leaves the cell empty
 * (used above the SL/Description columns). The spans must sum to the column count.
 */
data class ReportHeaderGroup(
    val label: String,
    val span: Int,
)

/** Convenience builder for a text cell. */
fun cellText(
    text: String,
    align: TextAlign? = null,
    bold: Boolean = false,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    startPadding: Dp = 0.dp,
    highlight: Color? = null,
): ReportTableCell.Text = ReportTableCell.Text(text, align, bold, color, maxLines, startPadding, highlight)

/** A cell that opens something: the text underlined in the action colour, tappable. */
fun cellLink(text: String, maxLines: Int = 2, onClick: () -> Unit): ReportTableCell = ReportTableCell.Slot {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
        maxLines = maxLines,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = CellPadH, vertical = CellPadV),
    )
}

// stickyHeader is stable on the current BOM; the opt-in only covers an older one.
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <T> ReportTable(
    columns: List<ReportColumn<T>>,
    data: List<T>,
    modifier: Modifier = Modifier,
    footerRows: List<List<ReportFooterCell>> = emptyList(),
    /** Optional top-tier grouped header row (spans must sum to [columns].size). */
    headerGroups: List<ReportHeaderGroup>? = null,
    /**
     * The current sort, matched against a column's [ReportColumn.sortKey]. Only
     * drawn — and only meaningful — when [onSortChange] is supplied too.
     */
    sort: TableSortChoice? = null,
    /**
     * Called when a sortable column's header is tapped, with the next choice
     * (ascending → descending → null = unsorted). Null leaves every header inert
     * and keeps the plain table every other report has always had.
     */
    onSortChange: ((TableSortChoice?) -> Unit)? = null,
    noDataMessage: String = "No data found",
    /** Per-row background (e.g. summary/opening-balance rows). Null = default. */
    rowBackground: ((row: T, index: Int) -> Color?)? = null,
    /**
     * When true (the default) the table fills its parent and owns the vertical
     * scroll, composing only the rows on screen — pass the screen's filters as
     * [above] so the whole page is this one lazy list. Set false ONLY for a
     * short table embedded inside an existing scroll (Profit & Loss, Balance
     * Sheet stack several tables); it then wraps its content height and
     * composes every row at once.
     */
    scrollable: Boolean = true,
    /**
     * A row drawn as one full-width band instead of cells — the web's heading
     * rows that span the table (`<td colSpan={n}>`): a customer, an invoice, a
     * section title. Return null for an ordinary row.
     */
    bandRow: ((row: T, index: Int) -> (@Composable () -> Unit)?)? = null,
    /**
     * Screen content that scrolls away above the column header, in the same
     * lazy list as the rows: the filter form, summary tiles, and — while
     * [showTable] is false — the loading / error / "choose filters" state. It
     * is as wide as the screen and stays put when the table scrolls sideways.
     */
    above: (@Composable () -> Unit)? = null,
    /** Screen content after the totals (notes, pagination), same rules as [above]. */
    below: (@Composable () -> Unit)? = null,
    /**
     * False draws only [above] and [below] — no header, rows or "no data" line.
     * A screen keeps ONE ReportTable call for every state (so the filters keep
     * their place and their state) and flips this once it has rows to show.
     */
    showTable: Boolean = true,
    /**
     * A stable id per row, when the data has one. Ignored (index keys) unless
     * every row's key is distinct, so a duplicate id can never crash the list.
     * Must be a type a Bundle can hold (String, Int, Long).
     */
    rowKey: ((row: T, index: Int) -> Any)? = null,
    /**
     * True while a result that is already on screen reloads: the rows stay
     * where they are and the shared loader floats over them. The first load
     * (nothing to keep) still draws its loader in [above]. Lazy table only.
     */
    reloading: Boolean = false,
) {
    // A fixed column widens to its longest one-line value, so a big amount
    // (1,78,76,95,691.00) shows in full instead of ending in "..." (owner,
    // 2026-12-04). The table already scrolls sideways when it is too wide.
    val measurer = rememberTextMeasurer()
    val cellStyle = MaterialTheme.typography.bodySmall
    val density = LocalDensity.current
    @Suppress("NAME_SHADOWING")
    val columns = remember(columns, data, footerRows, cellStyle, density) {
        fitFixedColumns(columns, data, footerRows) { text ->
            with(density) {
                measurer.measure(text, cellStyle.copy(fontWeight = AppFontWeight.Bold), maxLines = 1)
                    .size.width.toDp()
            }
        }
    }
    // "Total" in the narrow serial column would be cut to "..."; it runs on over
    // the blank cells beside it instead.
    @Suppress("NAME_SHADOWING")
    val footerRows = remember(footerRows, columns) {
        footerRows.map { footer ->
            // A total that stops short (no cell under ACTION / VOUCHER) still
            // carries its band to the table's right edge.
            val missing = (columns.size - footer.sumOf { it.colSpan }).coerceAtLeast(0)
            spreadSerialLabel(footer, columns) + List(missing) { ReportFooterCell(ReportTableCell.Empty) }
        }
    }
    val fixed = columns.all { it.width is ReportColWidth.Fixed }
    val hScroll = rememberScrollState()

    // A HorizontalDivider fills its max width, but a horizontally-scrolling table
    // gives its children an *unbounded* width — so the divider collapses to 0 and
    // no row line is drawn. Size the dividers to the summed column width instead.
    val tableWidth: Dp? = remember(columns) {
        if (!fixed) {
            null
        } else {
            (columns.fold(0.dp) { acc, c -> acc + (c.width as ReportColWidth.Fixed).dp } +
                GridLine * (columns.size - 1)).coerceAtLeast(0.dp)
        }
    }
    val dividerModifier: Modifier = if (tableWidth != null) Modifier.width(tableWidth) else Modifier

    // Header: a two-tier grouped header when headerGroups is set — leading
    // ungrouped (blank-label) columns merge across both tiers — else a single
    // header row. The body scrolls under it.
    val columnHeader: @Composable () -> Unit = {
        Column {
            if (headerGroups != null) {
                GroupedHeader(columns = columns, groups = headerGroups, fixed = fixed)
            } else {
                Row(modifier = rowWidth(fixed).background(MaterialTheme.appColors.fieldFill)) {
                    columns.forEachIndexed { i, col ->
                        if (i > 0) GridVGap()
                        // Centre vertically so a one-line header sits level with one
                        // that wraps to two lines (e.g. "M. Days").
                        val baseMod = colWidth(col.width)
                            .align(Alignment.CenterVertically)
                            .padding(horizontal = CellPadH, vertical = CellPadV)
                        val sortable = onSortChange != null && col.sortKey != null
                        val active = sortable && sort?.key == col.sortKey
                        if (sortable) {
                            Row(
                                modifier = baseMod.clickable {
                                    val key = col.sortKey!!
                                    // asc → desc → unsorted, then round again.
                                    val next = when {
                                        !active -> TableSortChoice(key, ascending = true)
                                        sort?.ascending == true -> TableSortChoice(key, ascending = false)
                                        else -> null
                                    }
                                    onSortChange!!(next)
                                },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = col.header,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = AppFontWeight.Bold,
                                    color = MaterialTheme.appColors.text,
                                    textAlign = col.headerAlign,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (active) {
                                    Text(
                                        text = if (sort?.ascending == true) "▲" else "▼",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.appColors.text,
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = col.header,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = AppFontWeight.Bold,
                                color = MaterialTheme.appColors.text,
                                textAlign = col.headerAlign,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = baseMod,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                modifier = dividerModifier,
                thickness = 2.dp,
                color = MaterialTheme.appColors.borderStrong,
            )
        }
    }

    // No IntrinsicSize.Min on the rows: with row hairlines only (no vertical
    // rules to stretch) a Row already wraps its tallest cell and centres the
    // rest, and the intrinsic pass measured every cell twice.
    val bodyRow: @Composable (Int, T) -> Unit = { index, row ->
        val ownBg = rowBackground?.invoke(row, index)
        // Tinted rows (summary/total bands) rule in their own on-colour
        // so the lines stay visible; plain rows keep the white body rule.
        val lineColor = gridLineColorFor(ownBg)
        // Every other plain row carries a faint stripe, so the eye can
        // follow one row across a table that scrolls sideways. A row the
        // screen has already tinted keeps its own colour.
        // On a dark page the stripe takes the brand's light blue rather than
        // the white ink: white at 6% over navy read as a grey band.
        val stripeInk = if (androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f) {
            androidx.compose.material3.MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)
        } else {
            LocalContentColor.current.asStripe()
        }
        val bg = ownBg ?: if (index % 2 == 1) stripeInk else null
        val band = bandRow?.invoke(row, index)
        Column {
            if (band != null) {
                Box(
                    modifier = dividerModifier
                        .then(rowWidth(fixed))
                        .background(ownBg ?: MaterialTheme.colorScheme.surfaceVariant),
                ) { band() }
            } else {
                var rowMod = rowWidth(fixed)
                if (bg != null) rowMod = rowMod.background(bg)
                Row(modifier = rowMod) {
                    columns.forEachIndexed { i, col ->
                        if (i > 0) GridVGap()
                        RenderCell(col.width, col.align, col.render(row, index))
                    }
                }
            }
            HorizontalDivider(modifier = dividerModifier, color = lineColor)
        }
    }

    val footer: @Composable () -> Unit = {
        Column {
            if (footerRows.isNotEmpty()) {
                HorizontalDivider(
                    modifier = dividerModifier,
                    thickness = 2.dp,
                    color = MaterialTheme.appColors.borderStrong,
                )
                // The same band the in-body summary rows use, so a total reads
                // as a total whether it is a row or the footer.
                val footerBg = MaterialTheme.colorScheme.secondaryContainer
                val footerLine = gridLineColorFor(footerBg)
                footerRows.forEach { footer ->
                    Row(modifier = rowWidth(fixed).background(footerBg)) {
                        var colIndex = 0
                        footer.forEachIndexed { i, fc ->
                            if (i > 0) GridVGap()
                            RenderFooterCell(columns, colIndex, fc, fixed)
                            colIndex += fc.colSpan
                        }
                    }
                    HorizontalDivider(modifier = dividerModifier, color = footerLine)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    val noData: @Composable (Modifier) -> Unit = { m ->
        Box(
            modifier = m.padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = noDataMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.appColors.textOnScreenMuted,
            )
        }
    }
    val isEmpty = data.isEmpty() && footerRows.isEmpty()

    if (!scrollable) {
        // Embedded in a parent's scroll (P&L, Balance Sheet): plain Column,
        // every row composed. Only for short tables.
        Column(modifier = modifier) {
            above?.invoke()
            if (showTable) {
                Column(modifier = if (fixed) Modifier.horizontalScroll(hScroll) else Modifier) {
                    columnHeader()
                    if (isEmpty) {
                        noData(rowWidth(fixed))
                    } else {
                        data.forEachIndexed { index, row -> bodyRow(index, row) }
                        footer()
                    }
                }
            }
            below?.invoke()
        }
        return
    }

    // Row ids are used as lazy keys only when all distinct — a duplicate key
    // crashes a LazyColumn, and a report row id is the server's to get wrong.
    val keys: List<Any>? = remember(data, rowKey) {
        rowKey?.let { k -> data.mapIndexed { i, row -> k(row, i) } }
            ?.takeIf { it.toSet().size == it.size }
    }

    // Lazy: a ledger of thousands of rows composes only what is on screen.
    // ONE horizontal scroll wraps the whole list, so every row moves together
    // for free; [above]/[below] are screen-wide and shifted back by the scroll
    // offset, so the filters stay put while the table slides under the thumb.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewport = if (constraints.hasBoundedWidth) maxWidth else tableWidth ?: 0.dp
        val listModifier = if (tableWidth != null) {
            Modifier
                .fillMaxHeight()
                .horizontalScroll(hScroll)
                // At least the screen, so [above] always has room to sit in.
                .width(max(tableWidth, viewport))
        } else {
            Modifier.fillMaxSize()
        }
        val pinned = if (tableWidth != null) {
            Modifier.width(viewport).offset { IntOffset(hScroll.value, 0) }
        } else {
            Modifier.fillMaxWidth()
        }
        LazyColumn(modifier = listModifier) {
            if (above != null) {
                item(contentType = "above") { Column(modifier = pinned) { above() } }
            }
            if (showTable) {
                // Sticky: the column names stay in view down a long ledger.
                stickyHeader(contentType = "columns") { _ -> columnHeader() }
                if (isEmpty) {
                    item(contentType = "empty") { noData(pinned) }
                } else {
                    itemsIndexed(
                        items = data,
                        key = keys?.let { ks -> { index: Int, _: T -> ks[index] } },
                        contentType = { index, row ->
                            if (bandRow?.invoke(row, index) != null) "band" else "row"
                        },
                    ) { index, row -> bodyRow(index, row) }
                    // ponytail: totals are the last item, not pinned to the bottom;
                    // pin them in a Column under the list if users ask for it.
                    item(contentType = "footer") { footer() }
                }
            }
            if (below != null) {
                item(contentType = "below") { Column(modifier = pinned) { below() } }
            }
        }
        LoadingOverlay(reloading)
    }
}

@Composable
private fun RowScope.RenderCell(
    width: ReportColWidth,
    columnAlign: TextAlign,
    cell: ReportTableCell,
) {
    // Centre every cell vertically so short cells sit level with a tall neighbour
    // (a 2-line name, a multi-line voucher list) instead of sticking to the top.
    val base = colWidth(width).align(Alignment.CenterVertically)
    when (cell) {
        is ReportTableCell.Slot -> Box(modifier = base) { cell.content() }

        ReportTableCell.Empty ->
            Box(modifier = base.padding(horizontal = CellPadH, vertical = CellPadV)) {}

        is ReportTableCell.Text -> if (cell.highlight != null) {
            // The box hugs the text, so the Box carries the cell padding and the
            // alignment, and the bordered text sizes to its content. Vertical
            // padding drops by 2 so the border's inner 2dp keeps the row rhythm.
            Box(
                modifier = base.padding(
                    start = CellPadH + cell.startPadding,
                    end = CellPadH,
                    top = CellPadV - 2.dp,
                    bottom = CellPadV - 2.dp,
                ),
                contentAlignment = when (cell.align ?: columnAlign) {
                    TextAlign.End -> Alignment.CenterEnd
                    TextAlign.Center -> Alignment.Center
                    else -> Alignment.CenterStart
                },
            ) {
                HighlightedText(
                    text = cell.text,
                    borderColor = cell.highlight,
                    color = cell.color,
                    fontWeight = if (cell.bold) AppFontWeight.Bold else AppFontWeight.Normal,
                    textAlign = cell.align ?: columnAlign,
                    maxLines = cell.maxLines,
                )
            }
        } else {
            Text(
                text = cell.text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (cell.bold) AppFontWeight.Bold else AppFontWeight.Normal,
                color = cell.color,
                textAlign = cell.align ?: columnAlign,
                maxLines = cell.maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = base.padding(
                    start = CellPadH + cell.startPadding,
                    end = CellPadH,
                    top = CellPadV,
                    bottom = CellPadV,
                ),
            )
        }
    }
}

/**
 * Two-tier header. Each [ReportHeaderGroup] with a blank label is a single column
 * that **merges** across both tiers (its own header, vertically centred — e.g.
 * "#", "DESCRIPTION"); a labelled group shows the group name on top with its
 * member columns' sub-headers (e.g. Dr/Cr) beneath. The whole header is one row
 * of [IntrinsicSize.Min] height, so the merged cells stretch to the group height.
 */
@Composable
private fun <T> GroupedHeader(
    columns: List<ReportColumn<T>>,
    groups: List<ReportHeaderGroup>,
    fixed: Boolean,
) {
    Row(
        modifier = rowWidth(fixed)
            .background(MaterialTheme.appColors.fieldFill)
            .height(IntrinsicSize.Min),
    ) {
        var start = 0
        groups.forEachIndexed { gi, group ->
            if (gi > 0) GridVGap()
            val members = columns.subList(start, start + group.span)
            val sectionMod = spanWidth(members)

            if (group.label.isBlank()) {
                // Merged cell: the single column's own header, full header height.
                val col = members.first()
                Box(
                    modifier = sectionMod.fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    HeaderText(col.header, col.headerAlign)
                }
            } else {
                // Group label on top, member sub-headers beneath.
                Column(modifier = sectionMod) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        HeaderText(group.label, TextAlign.Center)
                    }
                    HorizontalDivider(color = gridLineColor())
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    ) {
                        members.forEachIndexed { mi, col ->
                            if (mi > 0) GridVGap()
                            Box(modifier = colWidth(col.width)) {
                                HeaderText(col.header, col.headerAlign)
                            }
                        }
                    }
                }
            }
            start += group.span
        }
    }
}

/** Bold, on-primary header text used by [GroupedHeader]. */
@Composable
private fun HeaderText(text: String, align: TextAlign) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = AppFontWeight.Bold,
        color = MaterialTheme.appColors.text,
        textAlign = align,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CellPadH, vertical = CellPadV),
    )
}

/**
 * The width of a cell spanning [members] — a grouped header or a footer cell.
 * One column takes that column's own width, so a table that mixes fixed and
 * weighted columns (Sales Summary) lines up. Before, the span was assumed to be
 * all-fixed or all-weight, and a mixed table crashed on the cast.
 */
private fun <T> RowScope.spanWidth(members: List<ReportColumn<T>>): Modifier {
    if (members.size == 1) return colWidth(members.first().width)
    var total = GridLine * (members.size - 1)
    var weight = 0f
    members.forEach {
        when (val w = it.width) {
            is ReportColWidth.Fixed -> total += w.dp
            is ReportColWidth.Weight -> weight += w.weight
        }
    }
    // ponytail: a multi-column span mixing both kinds takes its weight share only and
    // drops the fixed members' width; add a trailing spacer if a report ever needs one.
    return if (weight == 0f) Modifier.width(total) else Modifier.weight(weight)
}

/** A footer cell spans [ReportFooterCell.colSpan] columns starting at [start]. */
@Composable
private fun <T> RowScope.RenderFooterCell(
    columns: List<ReportColumn<T>>,
    start: Int,
    footerCell: ReportFooterCell,
    fixed: Boolean,
) {
    // A footer that counts a column too many must not take the page down.
    if (start >= columns.size) return
    val spanned = columns.subList(start, (start + footerCell.colSpan).coerceAtMost(columns.size))
    val columnAlign = spanned.first().align
    val base: Modifier = spanWidth(spanned)

    when (val cell = footerCell.cell) {
        is ReportTableCell.Slot -> Box(modifier = base) { cell.content() }

        ReportTableCell.Empty ->
            Box(modifier = base.padding(horizontal = CellPadH, vertical = CellPadV)) {}

        is ReportTableCell.Text -> Text(
            text = cell.text,
            style = MaterialTheme.typography.bodySmall,
            // A total reads as a total: always bold, on the band's own ink
            fontWeight = AppFontWeight.Bold,
            // The footer band's own ink; an explicit cell colour still wins.
            color = if (cell.color == Color.Unspecified) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                cell.color
            },
            textAlign = cell.align ?: columnAlign,
            maxLines = cell.maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = base.padding(
                start = CellPadH + cell.startPadding,
                end = CellPadH,
                top = CellPadV,
                bottom = CellPadV,
            ),
        )
    }
}

/** Column sizing inside a [Row]: fixed width or a proportional weight. */
private fun RowScope.colWidth(width: ReportColWidth): Modifier = when (width) {
    is ReportColWidth.Fixed -> Modifier.width(width.dp)
    is ReportColWidth.Weight -> Modifier.weight(width.weight)
}

/** Fixed tables size to content (scrollable); fluid tables fill the width. */
@Composable
private fun rowWidth(fixed: Boolean): Modifier =
    if (fixed) Modifier else Modifier.fillMaxWidth()

/** The row hairline: the backdrop's on-colour at the theme's grid-line alpha. */
@Composable
private fun gridLineColor(): Color = MaterialTheme.appColors.gridLine

/**
 * The grid-line colour for a row on a tinted band (summary / total / footer
 * rows): the band's own on-colour, so the lines read as a visible theme rule
 * instead of the white body rule that vanishes on a pale band. Falls back to the
 * body colour for untinted rows (or a background outside the colour scheme).
 */
@Composable
private fun gridLineColorFor(rowBackground: Color?): Color {
    if (rowBackground == null) return gridLineColor()
    val on = contentColorFor(rowBackground)
    return if (on == Color.Unspecified) gridLineColor() else on.asGridLine()
}

/**
 * Design C draws row hairlines only. The column gap keeps the old rule's width,
 * so header groups and footer col-spans still add up ([spanWidth]).
 */
@Composable
private fun GridVGap() {
    Spacer(Modifier.width(GridLine))
}

/**
 * [columns] with each [ReportColWidth.Fixed] column widened, when needed, to
 * fit its longest text cell (body and single-span footer cells).
 * Only the few longest strings are measured: a ledger can have thousands of rows.
 */
private fun <T> fitFixedColumns(
    columns: List<ReportColumn<T>>,
    data: List<T>,
    footerRows: List<List<ReportFooterCell>>,
    measure: (String) -> Dp,
): List<ReportColumn<T>> = columns.mapIndexed { i, col ->
    val width = col.width as? ReportColWidth.Fixed ?: return@mapIndexed col
    // The serial column is as narrow as its longest number allows, whatever
    // width its screen wrote, and is headed "#" everywhere (owner, 2026-12-07).
    if (col.header.trim().lowercase() in SerialHeaders) {
        val longest = data.indices.mapNotNull { (col.render(data[it], it) as? ReportTableCell.Text)?.text }
            .maxByOrNull { it.length }.orEmpty()
        val fit = maxOf(measure(longest.ifEmpty { "#" }), measure("#")) + CellPadH * 2 + 2.dp
        return@mapIndexed col.copy(header = "#", width = ReportColWidth.Fixed(fit), align = TextAlign.Center, headerAlign = TextAlign.Center)
    }
    val cells = data.mapIndexedNotNull { index, row -> col.render(row, index) as? ReportTableCell.Text }
        .toMutableList()
    footerRows.forEach { footer ->
        var at = 0
        footer.forEach { fc ->
            if (at == i && fc.colSpan == 1) (fc.cell as? ReportTableCell.Text)?.let(cells::add)
            at += fc.colSpan
        }
    }
    // A cell allowed to wrap (a name, a narration) goes on one line too -- the
    // table scrolls, so there is no need to stack it (owner, 2026-12-04) -- up
    // to [MaxWrapFit]; text longer than that still wraps at that width.
    val need = cells.filter { it.text.isNotEmpty() }
        .sortedByDescending { it.text.length + it.startPadding.value / 6 }
        .take(3)
        .maxOfOrNull {
            val w = measure(it.text) + CellPadH * 2 + it.startPadding + FitSlack
            if (it.maxLines > 1) minOf(w, MaxWrapFit) else w
        }
    if (need != null && need > width.dp) col.copy(width = ReportColWidth.Fixed(need)) else col
}

/**
 * A footer whose label sits alone in the serial column, with blank cells after
 * it: the label takes those cells too, so it reads in full.
 */
private fun <T> spreadSerialLabel(footer: List<ReportFooterCell>, columns: List<ReportColumn<T>>): List<ReportFooterCell> {
    val first = footer.firstOrNull() ?: return footer
    val label = first.cell as? ReportTableCell.Text ?: return footer
    if (first.colSpan != 1 || label.text.isBlank() || columns.firstOrNull()?.header != "#") return footer
    val blanks = footer.drop(1).takeWhile {
        it.cell == ReportTableCell.Empty || (it.cell as? ReportTableCell.Text)?.text?.isBlank() == true
    }
    val span = 1 + blanks.sumOf { it.colSpan }
    // A span that mixes fixed and weighted columns would lose its fixed widths (see spanWidth).
    if (blanks.isEmpty() || span > columns.size || columns.take(span).any { it.width !is ReportColWidth.Fixed }) return footer
    return listOf(ReportFooterCell(label.copy(align = label.align ?: TextAlign.Start), span)) + footer.drop(1 + blanks.size)
}

/** Headers that mean "row number", lower-cased. */
private val SerialHeaders = setOf("#", "sl", "sl.", "sl no", "sl. no.", "sl.no.", "sl no.", "s/n", "serial", "serial no")

/** The widest a wrapping column grows to put its text on one line. */
private val MaxWrapFit = 360.dp

/** Room for a highlight border and rounding, so a fitted value never just misses. */
private val FitSlack = 6.dp
