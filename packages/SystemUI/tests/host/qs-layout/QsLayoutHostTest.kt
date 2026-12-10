/* Copyright (C) 2026 The AlphaDroid Project. Licensed under the Apache License, Version 2.0. */
package com.android.systemui.qs.layout

import kotlin.random.Random

private var checks = 0

private fun expect(condition: Boolean, message: String) {
    checks++
    check(condition) { message }
}

fun main() {
    shortPanelHeights()
    mediaHistory()
    landscapeHeader()
    spans()
    packing()
    sliderGestures()
    overflowPaging()
    viewportPaging()
    editing()
    editorItems()
    editorMoves()
    editorSizes()
    editorRandom()
    classicEditing()
    oneListAndDefaultSize()
    compactFullRows()
    persistence()
    editorWrites()
    println("QS layouts: $checks policy, packing, editing, migration and persistence checks passed")
}

private fun shortPanelHeights() {
    expect(qsShortPanelHeight(0, 120, 400) == 0, "unmeasured content uses host height")
    expect(qsShortPanelHeight(600, 0, 400) == 0, "unmeasured footer uses host height")
    // Top has three rows; Full has one. Its footer must remain below Top's collapse bound.
    expect(qsShortPanelHeight(450, 170, 920) == 1090, "independent Top/Full rows")
    expect(qsShortPanelHeight(1200, 170, 920) == 1370, "tall Full still ends at its footer")
    for (quick in 1..1200 step 13) for (content in 1..1800 step 19) for (footer in
        listOf(1, 100, 170)) {
        val expanded = qsShortPanelHeight(content, footer, quick)
        expect(expanded > quick, "positive native expansion range")
        expect(expanded >= content + footer, "content and footer fit")
        val collapsedFraction = (quick - quick).toFloat() / (expanded - quick)
        val expandedFraction = (expanded - quick).toFloat() / (expanded - quick)
        expect(collapsedFraction == 0f && expandedFraction == 1f, "finite shade endpoints")
    }
}

private fun mediaHistory() {
    val personal = QsMediaHistoryEntry(0, "org.example.player")
    val work = QsMediaHistoryEntry(10, personal.packageName)
    expect(
        QsMediaHistoryEntry.decode(personal.packageName, 0) == personal,
        "legacy personal history",
    )
    expect(
        QsMediaHistoryEntry.decode(personal.packageName, 11)?.userId == 11,
        "legacy secondary user",
    )
    expect(
        QsMediaHistoryEntry.decode(work.encode(), 0) == work,
        "work profile survives persistence",
    )
    expect(personal.encode() != work.encode(), "same package in two profiles has different history")
    for (user in listOf(0, 10, 11, 150)) {
        val entry = personal.copy(userId = user)
        expect(
            QsMediaHistoryEntry.decode(entry.encode(), 99) == entry,
            "origin is not the record owner",
        )
    }
    for (raw in
        listOf(
            null,
            "",
            "  ",
            "v2:10:org.example",
            "v1:-1:org.example",
            "v1:bad:org.example",
            "v1:10:",
            "v1:10:org.example:extra",
            "org.example/player",
            "v1:2147483648:org.example",
        )) {
        expect(QsMediaHistoryEntry.decode(raw, 0) == null, "invalid media history: $raw")
    }
}

private fun spans() {
    expect(QsSpan.parse("17x1") == null && QsSpan.parse("1x5") == null, "serialization bounds")
    expect(QsSpan.parse("1x1x1") == null && QsSpan.parse("-1x1") == null, "bad span")
    expect(QsLayoutMode.fromSetting(-1) == QsLayoutMode.CURRENT, "unknown defaults to Current")
    expect(QsLayoutMode.entries.map { it.settingValue } == listOf(0, 1, 2), "stable model values")
    for (columns in 2..16) for (width in 1..16) for (height in 1..4) {
        val requested = QsSpan(width, height)
        expect(
            QsLayoutPolicy.span(
                QsLayoutMode.CLASSIC,
                QsGridSection.TILES,
                "wifi",
                requested,
                columns,
            ) == QsSpan(1, 1),
            "Classic projection",
        )
        expect(
            QsLayoutPolicy.span(
                QsLayoutMode.CURRENT,
                QsGridSection.TILES,
                "wifi",
                requested,
                columns,
            ) == QsSpan(width.coerceAtMost(2), 1),
            "Current projection",
        )
        QsControl.entries.forEach { control ->
            val expected =
                when (control) {
                    QsControl.BRIGHTNESS,
                    QsControl.VOLUME -> QsSpan(1, height.coerceIn(2, 4))
                    QsControl.BRIGHTNESS_HORIZONTAL,
                    QsControl.VOLUME_HORIZONTAL -> QsSpan(width.coerceIn(2, columns), 1)
                    QsControl.MEDIA -> QsSpan(width.coerceIn(2, columns), height.coerceIn(1, 2))
                    QsControl.RINGER -> QsSpan(2, 1)
                    else -> QsSpan(1, 1)
                }
            expect(control.coerceSpan(requested, columns) == expected, "${control.name} coercion")
            expect(
                control.isSpanAllowed(requested, columns) == (requested == expected),
                "${control.name} validation",
            )
        }
    }
    expect(QsControl.MEDIA.spans(7).max == QsSpan(7, 2), "media width is not hardcoded to four")
    expect(QsControl.BRIGHTNESS.nextSpan(QsSpan(1, 4), 4) == QsSpan(1, 2), "vertical wrap")
    expect(QsControl.VOLUME_HORIZONTAL.nextSpan(QsSpan(4, 1), 4) == QsSpan(2, 1), "horizontal wrap")
    expect(QsControl.VOLUME.resizeSpan(QsSpan(1, 2), 9, 1, 4) == QsSpan(1, 3), "vertical axis")
    expect(
        QsControl.BRIGHTNESS_HORIZONTAL.resizeSpan(QsSpan(2, 1), 1, 9, 4) == QsSpan(3, 1),
        "horizontal axis",
    )
    expect(
        QsControl.entries.filter { it.canUseTileGrid }.toSet() ==
            setOf(QsControl.AUTO_BRIGHTNESS, QsControl.VOLUME_MUTE),
        "control eligibility",
    )
    expect(
        QsLayoutPolicy.span(
            QsLayoutMode.CONTROL_CENTRE,
            QsGridSection.CONTROLS,
            QsControl.RINGER.id,
            QsSpan(2, 1),
            1,
        ) == null,
        "do not squeeze a fixed control",
    )
    expect(
        QsLayoutPolicy.columnRange(QsGridLayout.PORTRAIT_QS_CONTROLS, 4, 400) == 3..5,
        "portrait default range",
    )
    expect(
        QsLayoutPolicy.columnRange(QsGridLayout.SPLIT_SHADE_CONTROLS, 4, 800) == 3..4,
        "split width safeguard",
    )
}

private fun packing() {
    val fixed = QsLayoutItem("media", QsSpan(2, 2), QsGridPosition(2, 0))
    val small = QsLayoutItem("wifi", QsSpan(2, 1))
    val result = packItems(listOf(small, fixed), 4, 2)
    expect(result[1].column == 2 && result[1].row == 0, "explicit position reserved first")
    expect(result[0].column == 0 && result[0].row == 0, "remaining item packs in free cells")
    val hostile = QsLayoutItem("bad", QsSpan(1, 2), QsGridPosition(Int.MAX_VALUE, Int.MAX_VALUE))
    expect(packItems(listOf(hostile), 4, 6).single().row == 0, "overflow position recovered")
    expect(
        qsGridRowCount(listOf(hostile), 4, null) == 2,
        "unbounded pass cannot allocate huge rows",
    )
    val full = (0 until 6).map { QsLayoutItem("row$it", QsSpan(4, 1)) }
    expect(QsLayoutPolicy.fits(QsHost.QS, full, 4, 4, 4), "expanded six controls rows")
    expect(!QsLayoutPolicy.fits(QsHost.QQS, full, 4, 1, 4), "QQS reserves tile row")
    expect(!QsLayoutPolicy.fits(QsHost.SPLIT_SHADE, full, 4, 1, 4), "split reserves tile row")
    expect(QsLayoutPolicy.fits(QsHost.QQS, full, 4, 0, 4), "six shared rows without tiles")
    expect(qsVisibleTileRows(50, 4) == 3, "tiles page after three rows")
    val random = Random(1730)
    repeat(1500) {
        val columns = random.nextInt(2, 9)
        val rows = random.nextInt(1, 7)
        val items =
            List(random.nextInt(0, 25)) { index ->
                QsLayoutItem(
                    "item$index",
                    QsSpan(random.nextInt(1, columns + 1), random.nextInt(1, 5)),
                    if (random.nextBoolean())
                        QsGridPosition(random.nextInt(0, 9), random.nextInt(0, 8))
                    else null,
                )
            }
        val packed = packItems(items, columns, rows)
        val occupied = mutableSetOf<Pair<Int, Int>>()
        packed.forEach { placement ->
            expect(
                placement.column >= 0 &&
                    placement.row >= 0 &&
                    placement.column + placement.item.span.columns <= columns &&
                    placement.row + placement.item.span.rows <= rows,
                "packed bounds",
            )
            for (x in
                placement.column until placement.column + placement.item.span.columns) for (y in
                placement.row until placement.row + placement.item.span.rows) expect(
                occupied.add(x to y),
                "packed overlap",
            )
        }
        expect(canFitQsGridItems(items, columns, rows) == (packed.size == items.size), "fit parity")
        expect(packed == packItems(items, columns, rows), "packing deterministic")
    }
}

private fun editing() {
    val media = QsLayoutItem(QsControl.MEDIA.id, QsSpan(2, 2))
    val wifi = QsLayoutItem("wifi", QsSpan(2, 1))
    val controls = listOf(media, wifi)
    expect(
        !QsLayoutPolicy.canMove(
            QsLayoutMode.CONTROL_CENTRE,
            QsHost.QS,
            QsGridSection.TILES,
            media,
            controls,
            emptyList(),
            4,
            4,
        ),
        "media cannot move to tiles",
    )
    expect(
        QsLayoutPolicy.canMove(
            QsLayoutMode.CONTROL_CENTRE,
            QsHost.QS,
            QsGridSection.TILES,
            wifi,
            controls,
            emptyList(),
            4,
            4,
        ),
        "ordinary tile can move",
    )
    expect(
        !QsLayoutPolicy.canResize(
            QsLayoutMode.CLASSIC,
            QsHost.QS,
            QsGridSection.TILES,
            wifi,
            QsSpan(2, 1),
            emptyList(),
            4,
            1,
            4,
        ),
        "Classic cannot resize wide",
    )
    expect(
        !QsLayoutPolicy.canResize(
            QsLayoutMode.CONTROL_CENTRE,
            QsHost.QS,
            QsGridSection.CONTROLS,
            wifi,
            QsSpan(3, 1),
            controls,
            4,
            0,
            4,
        ),
        "reject arbitrary tile size",
    )
    val crowded =
        listOf(media, wifi, QsLayoutItem("full", QsSpan(4, 4)), QsLayoutItem("tail", QsSpan(2, 1)))
    expect(
        !QsLayoutPolicy.canResize(
            QsLayoutMode.CONTROL_CENTRE,
            QsHost.QS,
            QsGridSection.CONTROLS,
            media,
            QsSpan(4, 2),
            crowded,
            4,
            0,
            4,
        ),
        "legal span still must fit",
    )
    val auto = QsLayoutItem(QsControl.AUTO_BRIGHTNESS.id)
    expect(
        QsLayoutPolicy.canMove(
            QsLayoutMode.CONTROL_CENTRE,
            QsHost.QQS,
            QsGridSection.TILES,
            auto,
            listOf(auto),
            emptyList(),
            4,
            4,
        ),
        "auto can use tile grid",
    )
}

private val BRIGHTNESS = QsControl.BRIGHTNESS.id
private val MEDIA = QsControl.MEDIA.id
private val RINGER = QsControl.RINGER.id
private val AUTO = QsControl.AUTO_BRIGHTNESS.id

private fun control(id: String, span: QsSpan, column: Int? = null, row: Int = 0) =
    QsEditItem(
        QsGridSection.CONTROLS,
        QsLayoutItem(id, span, column?.let { QsGridPosition(it, row) }),
    )

private fun tile(id: String) = QsEditItem(QsGridSection.TILES, QsLayoutItem(id))

private fun List<QsEditItem>.ids(section: QsGridSection) =
    filter { it.section == section }.map { it.id }

private fun List<QsEditItem>.at(id: String) = first { it.id == id }.item

/** Classic edits order and membership only: no controls and no sizes but 1x1. */
private fun classicEditing() {
    QsHost.entries.forEach { host ->
        val rules = QsEditRules(host, 4, 4, QsLayoutMode.CLASSIC)
        val own = QsGridLayout.from(host, QsGridSection.TILES)
        val saved =
            QsPresentation(
                buildMap {
                    put(
                        QsGridLayout.from(host, QsGridSection.CONTROLS),
                        QsSavedGrid(order = listOf("wifi", MEDIA)),
                    )
                    // An order of its own, from before Classic's panels shared one list.
                    put(own, QsSavedGrid(order = listOf("cast"), columns = 3))
                    put(
                        QsGridLayout.PORTRAIT_QS_TILES,
                        QsSavedGrid(
                            order = listOf("wifi", "bt", MEDIA, "cast"),
                            spans = mapOf("wifi" to QsSpan(2, 1)),
                            columns = 5,
                        ),
                    )
                }
            )
        val items = rules.items(saved, listOf("wifi", "bt", "cast"))
        expect(items.ids(QsGridSection.CONTROLS).isEmpty(), "Classic has no controls on $host")
        expect(
            items.ids(QsGridSection.TILES) == listOf("wifi", "bt", "cast"),
            "tile order on $host",
        )
        expect(items.all { it.item.span == QsSpan.TileDefault }, "Classic tiles are 1x1 on $host")
        expect(rules.add(items, MEDIA) == null, "the player does not join Classic on $host")
        expect(rules.add(items, AUTO) == null, "a 1x1 control does not join Classic on $host")
        expect(
            rules.availableSpans(items, "wifi") == listOf(QsSpan.TileDefault),
            "one size on $host",
        )
        expect(rules.resize(items, "wifi", QsSpan(2, 1)) == null, "no resize on $host")
        expect(
            rules.moveToSection(items, "wifi", QsGridSection.CONTROLS) == null,
            "nowhere to move on $host",
        )
        val added = rules.add(items, "flashlight")?.last()
        expect(added == tile("flashlight"), "a tile joins Classic at 1x1, last, on $host")
        val moved = rules.moveBy(items, "cast", -2)
        expect(moved?.ids(QsGridSection.TILES) == listOf("cast", "wifi", "bt"), "reorder on $host")
        val written = rules.grids(saved, moved!!, setOf("wifi", "bt", "cast"))
        expect(
            written[QsGridLayout.PORTRAIT_QS_TILES] ==
                QsSavedGrid(
                    order = listOf("cast", "wifi", "bt"),
                    spans = mapOf("wifi" to QsSpan(2, 1)),
                    columns = 5,
                ),
            "the one list is written from $host, its size kept",
        )
        expect(
            own == QsGridLayout.PORTRAIT_QS_TILES || own !in written,
            "$host's own grid keeps its size and gets no list",
        )
    }
}

private fun compactFullRows() {
    val classic = QsLayoutMode.CLASSIC
    val cc = QsLayoutMode.CONTROL_CENTRE
    val qs = QsGridLayout.PORTRAIT_QS_TILES
    val five = QsPresentation(QsGridLayout.entries.associateWith { QsSavedGrid(rows = 5) })
    QsGridLayout.entries
        .filter { it.section == QsGridSection.TILES }
        .forEach { grid ->
            val most = if (grid == qs) 5 else 3
            expect(QsLayoutPolicy.maxTileRows(classic, grid) == most, "Classic's $grid rows")
            expect(QsLayoutPolicy.tileRows(five, grid, classic) == most, "Classic shows $most")
            expect(QsLayoutPolicy.maxTileRows(cc, grid) == 3, "Dashboard's $grid keeps three")
            expect(QsLayoutPolicy.tileRows(five, grid, cc) == 3, "and shows three")
        }
    expect(QsLayoutPolicy.tileRows(QsPresentation(), qs, classic) == 3, "Classic still starts at 3")
    val items = (1..30).map { tile("t$it") }
    expect(QsEditRules(QsHost.QS, 4, 5, classic).tileRows(items) == 5, "the editor offers five")
    expect(QsEditRules(QsHost.QQS, 4, 5, classic).tileRows(items) == 3, "three on top")
    expect(QsEditRules(QsHost.SPLIT_SHADE, 4, 5, classic).tileRows(items) == 3, "and split")
    expect(QsEditRules(QsHost.QS, 4, 5, cc).tileRows(items) == 3, "Dashboard three")
    val pages =
        qsViewportPages(
            emptyList(),
            4,
            items.map { it.item },
            5,
            6,
            QsLayoutPolicy.tileRows(five, qs, classic),
            242,
            309,
            45,
            17,
            Int.MAX_VALUE,
        )
    expect(pages.tileRows == 5 && pages.tiles.first().size == 25, "five rows to a page")
    val tight =
        qsViewportPages(
            emptyList(),
            4,
            items.map { it.item },
            5,
            6,
            5,
            242,
            309,
            45,
            17,
            qsGridHeight(4, 309, 45) + 45 + 17,
        )
    expect(tight.tileRows == 4, "a panel too short for five shows what fits")

    val db = mutableMapOf<Pair<Int, String>, String>()
    val store =
        QsLayoutStore(
            { user, key -> db[user to key] },
            { user, key, value ->
                db[user to key] = value
                true
            },
        )
    val grids = five.grids.filterKeys { it.section == QsGridSection.TILES }
    expect(store.update(0, classic, grids), "Classic write")
    val classicRows = store.load(0, classic).presentation.grids.mapValues { it.value.rows }
    expect(classicRows[qs] == 5, "Classic's full panel keeps five rows")
    expect(classicRows.filterKeys { it != qs }.values.all { it == null }, "the others do not")
    expect(store.update(0, cc, grids), "Dashboard write")
    expect(
        store.load(0, cc).presentation.grids.values.all { it.rows == null },
        "Dashboard keeps no five",
    )
    expect(QsLayoutCodec.decode(db.getValue(0 to QsLayoutStore.key(classic))) != null, "decodes")
}

private fun oneListAndDefaultSize() {
    val classic = QsLayoutMode.CLASSIC
    val cc = QsLayoutMode.CONTROL_CENTRE
    val qs = QsGridLayout.PORTRAIT_QS_TILES
    val qqs = QsGridLayout.PORTRAIT_QQS_TILES
    val split = QsGridLayout.SPLIT_SHADE_TILES
    QsGridLayout.entries.forEach { grid ->
        expect(
            QsLayoutPolicy.tileOrder(classic, grid) ==
                if (grid.section == QsGridSection.TILES) qs else grid,
            "Classic's $grid follows the full panel's list",
        )
        expect(QsLayoutPolicy.tileOrder(cc, grid) == grid, "Dashboard's $grid keeps its own")
        expect(
            QsLayoutPolicy.tileOrder(QsLayoutMode.CURRENT, grid) == grid,
            "Current has no list here",
        )
    }

    val db = mutableMapOf<Pair<Int, String>, String>()
    val store =
        QsLayoutStore(
            { user, key -> db[user to key] },
            { user, key, value ->
                db[user to key] = value
                true
            },
        )
    expect(
        store.update(
            0,
            classic,
            mapOf(
                qs to QsSavedGrid(order = listOf("wifi", "bt")),
                qqs to QsSavedGrid(order = listOf("bt"), columns = 4, rows = 2),
                split to QsSavedGrid(order = listOf("bt"), showLabels = false),
            ),
        ),
        "Classic write",
    )
    val grids = store.load(0, classic).presentation.grids
    expect(grids[qs]?.order == listOf("wifi", "bt"), "Classic keeps its one list")
    expect(
        grids[qqs] == QsSavedGrid(columns = 4, rows = 2),
        "Classic's top panel keeps its size, not a list",
    )
    expect(grids[split] == QsSavedGrid(showLabels = false), "and so does its split shade")
    expect(store.reset(store.load(0, classic), listOf("wifi", "bt"), emptyList()), "reset")
    expect(
        store.load(0, classic).presentation.grids.let { reset ->
            reset[qs]?.order == listOf("wifi", "bt") &&
                reset[qqs]?.order == null &&
                reset[split]?.order == null
        },
        "reset seeds only the one list",
    )

    val current = QsLayoutMode.CURRENT
    expect(QsLayoutStore.key(current) == "alpha_qs_current_v1", "Current's size record")
    expect(
        store.update(
            0,
            current,
            mapOf(
                qs to
                    QsSavedGrid(
                        order = listOf("wifi"),
                        spans = mapOf("wifi" to QsSpan(2, 1)),
                        columns = 6,
                        rows = 4,
                        showLabels = false,
                    ),
                qqs to QsSavedGrid(order = listOf("bt"), columns = 3, rows = 2),
                split to QsSavedGrid(columns = 4, rows = 2),
            ),
        ),
        "Current write",
    )
    val sized = store.load(0, current).presentation
    expect(sized.grids[qs] == QsSavedGrid(columns = 6, rows = 4), "Current keeps only its size")
    expect(sized.grids[qqs] == QsSavedGrid(rows = 2), "both panels share the full one's columns")
    expect(sized.grids[split] == null, "the split shade keeps AOSP's size")
    expect(store.update(0, current, mapOf(qs to QsSavedGrid(rows = 6))), "rows past the range")
    expect(store.load(0, current).presentation.grids[qs]?.rows == null, "are not kept")
    expect(store.update(0, current, mapOf(qqs to QsSavedGrid(rows = 4))), "top rows past it")
    expect(store.load(0, current).presentation.grids[qqs]?.rows == null, "neither")
    expect(store.load(0, cc).revision == null, "Current's record is its own")

    expect(QsDefaultGrid.rows(sized, QsDefaultGrid.QUICK, 2, portrait = true) == 2, "top rows")
    expect(QsDefaultGrid.rows(sized, QsDefaultGrid.PAGE, 3, portrait = true) == 4, "page rows")
    expect(QsDefaultGrid.rows(sized, QsDefaultGrid.PAGE, 3, portrait = false) == 3, "landscape")
    expect(QsDefaultGrid.rows(null, QsDefaultGrid.PAGE, 3, portrait = true) == 3, "unsaved")
    expect(
        QsDefaultGrid.rows(
            QsPresentation(mapOf(qs to QsSavedGrid(rows = 9))),
            QsDefaultGrid.PAGE,
            3,
            portrait = true,
        ) == 5,
        "rows held to the range",
    )
    expect(QsDefaultGrid.columns(sized, 4, portrait = false, 411) == 4, "landscape columns")
    expect(QsDefaultGrid.columns(QsPresentation(), 4, portrait = true, 411) == 4, "unsaved")
    expect(
        QsDefaultGrid.columns(sized, 4, portrait = true, 411) ==
            QsLayoutPolicy.columns(sized, qs, 4, 411, current),
        "saved columns, held to what fits",
    )
}

private fun editorItems() {
    val rules = QsEditRules(QsHost.QS, 4, 4)
    val controls = QsGridLayout.PORTRAIT_QS_CONTROLS
    val tiles = QsGridLayout.PORTRAIT_QS_TILES
    val saved =
        QsPresentation(
            mapOf(
                controls to
                    QsSavedGrid(
                        order = listOf("wifi", MEDIA, "gone"),
                        spans = mapOf("wifi" to QsSpan(2, 1), MEDIA to QsSpan(2, 2)),
                        positions = mapOf(MEDIA to QsGridPosition(2, 0)),
                    ),
                tiles to QsSavedGrid(order = listOf("wifi", "bt", "gone", "cast")),
                QsGridLayout.PORTRAIT_QQS_TILES to QsSavedGrid(order = listOf("cast")),
            )
        )
    val items = rules.items(saved, listOf("wifi", "bt", "cast"))
    expect(items.ids(QsGridSection.CONTROLS) == listOf("wifi", MEDIA), "shown controls")
    expect(items.ids(QsGridSection.TILES) == listOf("bt", "cast"), "a control is not a tile too")
    expect(items.at(MEDIA).position == QsGridPosition(2, 0), "saved position kept")
    expect(items.at("wifi").span == QsSpan(2, 1), "saved span kept")

    val pinned = rules.pinned(items)
    expect(pinned.at("wifi").position == QsGridPosition(0, 0), "free control pinned where it is")
    expect(pinned.at("bt").position == null, "tiles have no cells")

    val known = setOf("wifi", "bt", "cast")
    val grids = rules.grids(saved, items.filterNot { it.id == "bt" }, known)
    expect(grids.keys == setOf(controls, tiles), "only this host's grids are written")
    expect(grids.getValue(controls).order == listOf("wifi", MEDIA, "gone"), "unknown tile kept")
    expect(grids.getValue(tiles).order == listOf("cast", "gone"), "removed tile dropped")
    expect(grids.getValue(controls).positions["wifi"] == QsGridPosition(0, 0), "positions written")
    val again = QsPresentation(saved.grids + grids)
    expect(
        rules.items(again, listOf("wifi", "cast")) ==
            rules.pinned(items.filterNot { it.id == "bt" }),
        "the saved list reads back as it was edited",
    )
    expect(
        QsEditRules(QsHost.QQS, 4, 4).grids(saved, emptyList(), known).keys ==
            setOf(QsGridLayout.PORTRAIT_QQS_CONTROLS, QsGridLayout.PORTRAIT_QQS_TILES),
        "another host writes its own grids",
    )
    expect(
        qsPickerRows(listOf(QsSpan(2, 1), QsSpan(2, 1), QsSpan(1, 1), QsSpan(1, 2)), 4) { it } ==
            listOf(listOf(QsSpan(2, 1), QsSpan(2, 1)), listOf(QsSpan(1, 1)), listOf(QsSpan(1, 2))),
        "picker rows split on width and on height",
    )
    expect(rules.pickerSpan(MEDIA) == QsSpan(2, 2), "picker shows a control at its default")
    expect(rules.pickerSpan("cast") == QsSpan.TileDefault, "picker shows a tile at 1x1")
    expect(qsControlRows(QsHost.QS, true) == 6, "expanded keeps six rows with tiles")
    expect(qsControlRows(QsHost.QQS, true) == 5, "a shared budget keeps a row for tiles")
    expect(qsControlRows(QsHost.SPLIT_SHADE, false) == 6, "no tiles need no row")
    expect(QsLayoutPolicy.tileRows(QsPresentation(), QsGridLayout.PORTRAIT_QQS_TILES) == 2, "QQS")
    expect(QsLayoutPolicy.tileRows(QsPresentation(), tiles) == 3, "default expanded rows")
    expect(QsLayoutPolicy.showLabels(QsPresentation(), tiles), "expanded shows labels")
    expect(!QsLayoutPolicy.showLabels(QsPresentation(), QsGridLayout.PORTRAIT_QQS_TILES), "QQS")
    expect(
        QsLayoutPolicy.columns(
            QsPresentation(mapOf(tiles to QsSavedGrid(columns = 9))),
            tiles,
            4,
            411,
        ) == 5,
        "saved columns stay in range",
    )
    val split = QsGridLayout.SPLIT_SHADE_TILES
    val wide = QsLayoutPolicy.columnRange(split, 4, 900).last
    expect(
        QsLayoutPolicy.columns(QsPresentation(), split, 4, 900, QsLayoutMode.CLASSIC) == wide &&
            wide > 4,
        "Classic's split shade starts at its most columns",
    )
    expect(
        QsLayoutPolicy.columns(QsPresentation(), split, 4, 900) == 4,
        "Control centre's split shade starts at the default",
    )
    expect(
        QsLayoutPolicy.columns(QsPresentation(), tiles, 4, 411, QsLayoutMode.CLASSIC) == 4,
        "Classic's portrait starts at the default",
    )
    expect(
        QsLayoutPolicy.columns(
            QsPresentation(mapOf(split to QsSavedGrid(columns = 3))),
            split,
            4,
            900,
            QsLayoutMode.CLASSIC,
        ) == 3,
        "a chosen column count wins",
    )
}

private fun editorMoves() {
    val rules = QsEditRules(QsHost.QS, 4, 4)
    val pinned =
        listOf(
            control("wifi", QsSpan(2, 1), 0, 0),
            control("bt", QsSpan(2, 1), 2, 0),
            control(MEDIA, QsSpan(2, 2), 0, 1),
            control(BRIGHTNESS, QsSpan(1, 2), 2, 1),
            tile("cast"),
        )
    val covered = rules.moveToCell(pinned, "bt", QsGridPosition(2, 1), 6)!!
    expect(covered.at("bt").position == QsGridPosition(2, 1), "dragged item takes the cell")
    expect(covered.at(BRIGHTNESS).position == null, "what it covers packs anew")
    expect(covered.at(MEDIA).position == QsGridPosition(0, 1), "what it misses stays")
    expect(rules.moveToCell(pinned, "wifi", QsGridPosition(0, 0), 6) === pinned, "same cell")
    expect(rules.moveToCell(pinned, "nope", QsGridPosition(0, 0), 6) == null, "gone item")

    val full =
        (0 until 3).flatMap { row ->
            listOf(
                control("a$row", QsSpan(2, 1), 0, row),
                control("b$row", QsSpan(2, 1), 2, row),
            )
        }
    expect(rules.moveToCell(full, "a0", QsGridPosition(1, 1), 3) == null, "no room is refused")
    // A full grid: the two free cells the move leaves are not side by side, as the card it covers
    // needs, until the others move too.
    val tight =
        listOf(
            control("v", QsSpan(1, 1), 0, 0),
            control("w", QsSpan(2, 1), 1, 0),
            control("y", QsSpan(2, 1), 0, 1),
            control("z", QsSpan(2, 1), 2, 1),
            control("x", QsSpan(1, 1), 3, 0),
        )
    val repacked = rules.moveToCell(tight, "v", QsGridPosition(0, 1), 2)!!
    expect(repacked.at("v").position == QsGridPosition(0, 1), "it stays where it was dropped")
    expect(repacked.filter { it.id != "v" }.all { it.item.position == null }, "the rest pack anew")
    expect(canFitQsGridItems(repacked.map { it.item }, 4, 2), "and everything fits")
    val swap = rules.moveOnto(pinned, "wifi", "bt", null)
    expect(
        swap.at("wifi").position == QsGridPosition(2, 0) &&
            swap.at("bt").position == QsGridPosition(0, 0),
        "placed items swap",
    )
    val order = listOf(tile("a"), tile("b"), tile("c"), tile("d"))
    expect(
        rules.moveOnto(order, "a", "c", null).ids(QsGridSection.TILES) ==
            listOf("b", "c", "a", "d"),
        "moving later lands after the target",
    )
    expect(
        rules.moveOnto(order, "d", "b", null).ids(QsGridSection.TILES) ==
            listOf("a", "d", "b", "c"),
        "moving earlier lands before the target",
    )
    expect(
        rules.moveOnto(order, "a", "c", false).ids(QsGridSection.TILES) ==
            listOf("b", "a", "c", "d"),
        "insert before a wide target",
    )
    expect(rules.moveOnto(order, "a", "a", null) === order, "not onto itself")

    val toTiles = rules.moveToSection(pinned, "wifi", QsGridSection.TILES)!!
    expect(toTiles.at("wifi").span == QsSpan.TileDefault, "the tile grid is 1x1")
    expect(toTiles.at("wifi").position == null, "the tile grid has no cells")
    expect(toTiles.ids(QsGridSection.TILES) == listOf("cast", "wifi"), "joins the section's end")
    expect(rules.moveToSection(pinned, MEDIA, QsGridSection.TILES) == null, "media stays a control")
    expect(rules.moveToSection(pinned, "wifi", QsGridSection.CONTROLS) === pinned, "same section")
    val toControls = rules.moveToSection(pinned, "cast", QsGridSection.CONTROLS)!!
    expect(toControls.at("cast").span == QsSpan.TileDefault, "a tile starts compact in controls")
    expect(toControls.first { it.id == "cast" }.section == QsGridSection.CONTROLS, "it moved")
    val autoMoved =
        rules.moveToSection(listOf(control(AUTO, QsSpan(1, 1))), AUTO, QsGridSection.TILES)
    expect(autoMoved?.single()?.section == QsGridSection.TILES, "a 1x1 control can be a tile")
    val sixRows = (0 until 6).map { control("row$it", QsSpan(4, 1), 0, it) }
    expect(
        rules.moveToSection(sixRows + tile("cast"), "cast", QsGridSection.CONTROLS) == null,
        "a full grid takes nothing",
    )
    val shared = QsEditRules(QsHost.QQS, 4, 4)
    expect(
        shared.moveToSection(
            sixRows.take(5) + tile("cast") + tile("bt"),
            "cast",
            QsGridSection.CONTROLS,
        ) == null,
        "the shared budget keeps the tiles' row",
    )

    expect(
        rules.moveBy(order, "a", 1)!!.ids(QsGridSection.TILES) == listOf("b", "a", "c", "d"),
        "one step later",
    )
    expect(rules.moveBy(order, "a", -1) == null, "the first item has nowhere earlier to go")
    expect(rules.moveBy(order, "d", 1) == null, "the last item has nowhere later to go")
    val stepped = rules.moveBy(pinned, "bt", -1)!!
    expect(stepped.ids(QsGridSection.CONTROLS).first() == "bt", "a step along the controls' order")
    expect(
        stepped.filter { it.section == QsGridSection.CONTROLS }.all { it.item.position == null },
        "so that it shows, they pack anew",
    )

    val added = rules.add(pinned, "nfc")!!
    expect(added.first { it.id == "nfc" }.section == QsGridSection.TILES, "a tile joins the tiles")
    expect(rules.add(pinned, "wifi") == null, "already there")
    expect(
        rules.add(pinned, AUTO)!!.first { it.id == AUTO }.section == QsGridSection.TILES,
        "a 1x1 control joins the tiles",
    )
    val ringer = rules.add(pinned, RINGER)!!.first { it.id == RINGER }
    expect(
        ringer.section == QsGridSection.CONTROLS && ringer.item.span == QsSpan(2, 1),
        "a larger control joins the controls at its default",
    )
    expect(rules.add(sixRows, RINGER) == null, "no room for it")
    // Every other column taken: room for a tall control, none for a wide one until the rest move.
    val stripes =
        (0 until 6).flatMap { row ->
            listOf(control("l$row", QsSpan(1, 1), 0, row), control("r$row", QsSpan(1, 1), 2, row))
        }
    val tall = rules.add(stripes, QsControl.VOLUME.id)!!
    expect(tall.at("l0").position == QsGridPosition(0, 0), "a tall control leaves the rest alone")
    val wideId = QsControl.BRIGHTNESS_HORIZONTAL.id
    val wide = rules.add(stripes, wideId)!!
    expect(wide.at(wideId).span == QsSpan(2, 1), "a wide control fits once the rest pack anew")
    expect(wide.all { it.item.position == null }, "and they did")
    expect(QsEditRules(QsHost.QS, 1, 1).add(emptyList(), RINGER) == null, "wider than the grid")
}

private fun editorSizes() {
    val rules = QsEditRules(QsHost.QS, 4, 4)
    val media = control(MEDIA, QsSpan(2, 2), 0, 0)
    val slider = control(BRIGHTNESS, QsSpan(1, 2), 2, 0)
    val wifi = control("wifi", QsSpan(1, 1), 3, 0)
    val list = listOf(media, slider, wifi)
    expect(rules.resizable(media) && rules.resizable(slider) && rules.resizable(wifi), "resizable")
    expect(!rules.resizable(tile("cast")), "the tile grid is 1x1 only")
    expect(!rules.resizable(control(RINGER, QsSpan(2, 1))), "the ringer has one size")
    expect(!rules.resizable(control(AUTO, QsSpan(1, 1))), "the button has one size")
    expect(rules.nextSpan(slider) == QsSpan(1, 3), "a slider grows along itself")
    expect(rules.nextSpan(control(BRIGHTNESS, QsSpan(1, 4))) == QsSpan(1, 2), "and wraps")
    expect(rules.nextSpan(wifi) == QsSpan(2, 1), "a tile goes wide")
    expect(rules.nextSpan(control("wifi", QsSpan(2, 1))) == QsSpan(1, 1), "and back")
    expect(rules.nextSpan(media) == QsSpan(3, 2), "media grows across")
    expect(rules.nextSpan(control(MEDIA, QsSpan(4, 2))) == QsSpan(2, 2), "and wraps")
    expect(rules.draggedSpan(slider, QsSpan(1, 2), 5, 1) == QsSpan(1, 3), "a slider keeps its axis")
    expect(rules.draggedSpan(wifi, QsSpan(1, 1), 5, 5) == QsSpan(2, 1), "a tile stops at 2x1")
    expect(rules.resize(list, BRIGHTNESS, QsSpan(1, 4))!!.at(BRIGHTNESS).span == QsSpan(1, 4), "ok")
    expect(rules.resize(list, BRIGHTNESS, QsSpan(2, 2)) == null, "a slider has one width")
    expect(rules.resize(list, "wifi", QsSpan(3, 1)) == null, "a tile is not 3x1")
    expect(rules.resize(list, "nope", QsSpan(1, 1)) == null, "gone item")
    expect(
        rules.availableSpans(list, BRIGHTNESS) == listOf(QsSpan(1, 2), QsSpan(1, 3), QsSpan(1, 4)),
        "inspector offers only vertical slider sizes",
    )
    expect(
        rules.availableSpans(list, "wifi") == listOf(QsSpan(1, 1), QsSpan(2, 1)),
        "inspector caps ordinary controls at 2x1",
    )
    expect(
        rules.availableSpans(listOf(tile("cast")), "cast") == listOf(QsSpan(1, 1)),
        "inspector keeps the tile grid 1x1",
    )
    expect(rules.availableSpans(list, "gone").isEmpty(), "no inspector for a removed item")
    for (host in QsHost.entries) {
        for (columns in 2..6) {
            val inspectorRules = QsEditRules(host, columns, columns)
            for (id in QsControl.entries.map { it.id } + "wifi") {
                val initial = listOf(control(id, inspectorRules.pickerSpan(id)))
                val before = initial.toList()
                val offered = inspectorRules.availableSpans(initial, id)
                for (rows in QsSpan.MIN_ROWS..QsSpan.MAX_ROWS) for (width in
                    QsSpan.MIN_COLUMNS..QsSpan.MAX_COLUMNS) {
                    val span = QsSpan(width, rows)
                    expect(
                        (span in offered) ==
                            (span == initial.single().item.span ||
                                inspectorRules.resize(initial, id, span) != null),
                        "inspector agrees with the drag policy for $host/$columns/$id/$span",
                    )
                }
                expect(initial == before, "inspecting cannot change a saved layout")
            }
        }
    }

    val tall = (0 until 5).map { control("row$it", QsSpan(4, 1), 0, it + 1) }
    val crowded = tall + control(BRIGHTNESS, QsSpan(1, 2), 0, 0)
    expect(rules.resize(crowded, BRIGHTNESS, QsSpan(1, 3)) == null, "no room below is refused")
    expect(
        QsSpan(1, 3) !in rules.availableSpans(crowded, BRIGHTNESS),
        "inspector hides a size that does not fit",
    )
    // Five free cells, but none two rows tall until the two loose ones move out of the way.
    val scattered =
        listOf(
            control("a", QsSpan(1, 1), 0, 0),
            control("b", QsSpan(1, 1), 2, 0),
            control(MEDIA, QsSpan(2, 1), 1, 1),
        ) + (2 until 6).map { control("row$it", QsSpan(4, 1), 0, it) }
    val roomy = rules.resize(scattered, MEDIA, QsSpan(4, 1))
    expect(roomy?.at(MEDIA)?.span == QsSpan(4, 1), "the media card takes the whole row")
}

private fun editorRandom() {
    val random = Random(1731)
    val ids = listOf("wifi", "bt", "cast", "nfc", "alarm") + QsControl.entries.map { it.id }
    repeat(3000) {
        val columns = random.nextInt(2, 7)
        val host = QsHost.entries[random.nextInt(QsHost.entries.size)]
        val rules = QsEditRules(host, columns, random.nextInt(2, 7))
        var items = emptyList<QsEditItem>()
        repeat(40) {
            val id = ids[random.nextInt(ids.size)]
            val cell = QsGridPosition(random.nextInt(0, columns), random.nextInt(0, 6))
            val next =
                when (random.nextInt(7)) {
                    0, 1 -> rules.add(items, id)
                    2 -> rules.moveToSection(items, id, QsGridSection.entries[random.nextInt(2)])
                    3 -> rules.moveToCell(items, id, cell, rules.controlRows(items))
                    4 ->
                        items
                            .firstOrNull { it.id == id }
                            ?.let { rules.resize(items, id, rules.nextSpan(it)) }
                    5 -> rules.moveBy(items, id, if (random.nextBoolean()) 1 else -1)
                    else -> rules.moveOnto(items, id, ids[random.nextInt(ids.size)], null)
                }
            if (next != null) {
                expect(next.map { it.id }.toSet().size == next.size, "an item appears once")
                val before = items.map { it.id }.toSet()
                val added = next.map { it.id }.toSet() - before
                expect(added.size <= 1, "at most one item arrives")
                expect((before - next.map { it.id }.toSet()).isEmpty(), "nothing is lost")
                next.forEach { item ->
                    expect(
                        QsLayoutPolicy.span(
                            QsLayoutMode.CONTROL_CENTRE,
                            item.section,
                            item.id,
                            item.item.span,
                            rules.columns(item.section),
                        ) == item.item.span,
                        "every item keeps a legal size",
                    )
                }
                items = next
            }
        }
        val saved = QsPresentation(rules.grids(QsPresentation(), items, ids.toSet()))
        expect(
            rules.items(saved, ids) ==
                rules.pinned(items).filter { it.section == QsGridSection.CONTROLS } +
                    items.filter { it.section == QsGridSection.TILES },
            "what is written reads back",
        )
    }
}

private fun editorWrites() {
    val db = mutableMapOf<Pair<Int, String>, String>()
    val store =
        QsLayoutStore(
            { user, key -> db[user to key] },
            { user, key, value ->
                db[user to key] = value
                true
            },
        )
    val cc = QsLayoutMode.CONTROL_CENTRE
    val qs = QsGridLayout.PORTRAIT_QS_TILES
    val qqs = QsGridLayout.PORTRAIT_QQS_TILES
    expect(store.update(0, cc, mapOf(qs to QsSavedGrid(order = listOf("a")))), "first write")
    expect(store.update(0, cc, mapOf(qqs to QsSavedGrid(order = listOf("b")))), "burst, no refresh")
    expect(store.update(0, cc, mapOf(qs to QsSavedGrid(order = listOf("c")))), "and again")
    val grids = store.load(0, cc).presentation.grids
    expect(grids.getValue(qs).order == listOf("c"), "the last edit wins")
    expect(grids.getValue(qqs).order == listOf("b"), "another host's edit survives")
    expect(store.load(10, cc).revision == null, "another user is untouched")
    expect(store.load(0, QsLayoutMode.CLASSIC).revision == null, "another model is untouched")
    val stale = store.load(0, cc)
    expect(store.update(0, cc, mapOf(qs to QsSavedGrid(order = listOf("d")))), "a newer edit")
    expect(!store.save(stale, stale.presentation), "the record's own check still holds")
}

private fun persistence() {
    val db = mutableMapOf<Pair<Int, String>, String>()
    val writes = mutableListOf<Pair<Int, String>>()
    fun store() =
        QsLayoutStore(
            { user, key -> db[user to key] },
            { user, key, value ->
                db[user to key] = value
                writes += user to key
                true
            },
        )
    val currentKey = 0 to "sysui_qs_tiles"
    db[currentKey] = "wifi,bt,flashlight"
    val legacy =
        mapOf(
            "ax_qs_control_order" to "wifi,control:brightness_vertical,control:media,sound",
            "ax_qs_tile_order" to "bt,flashlight,custom(pkg/.Tile)",
            "ax_qs_spans" to "wifi=2x1,control:brightness_vertical=1x4,control:media=7x2,sound=2x1",
            "ax_qs_control_positions" to "wifi=2:0,control:brightness_vertical=0:1",
            "ax_qs_control_columns" to "5",
            "ax_qs_show_tile_labels" to "0",
            "ax_qs_landscape_control_order" to "bt",
            "ax_qs_landscape_spans" to "bt=2x1",
            "ax_qs_landscape_control_positions" to "bt=1:0",
            "ax_qqs_order" to "wifi,bt,control:volume_vertical",
            "ax_qqs_spans" to "wifi=2x1,bt=1x1,control:volume_vertical=1x3",
        )
    legacy.forEach { (key, value) -> db[0 to key] = value }
    val cc = QsLayoutMode.CONTROL_CENTRE
    val classic = QsLayoutMode.CLASSIC
    val qs = QsGridLayout.PORTRAIT_QS_CONTROLS
    val qqs = QsGridLayout.PORTRAIT_QQS_CONTROLS
    val split = QsGridLayout.SPLIT_SHADE_CONTROLS
    val tiles = listOf("wifi", "bt", "flashlight", "custom(pkg/.Tile)")
    val loaded = store().load(0, cc)
    expect(writes.isEmpty(), "observing does not initialize")
    expect(
        loaded.presentation.grids.getValue(qs).order ==
            listOf("wifi", "control:brightness", "control:media", "control:ringer"),
        "legacy aliases",
    )
    expect(
        loaded.presentation.grids.getValue(qqs).order == listOf("wifi", "control:volume"),
        "old single order splits by legal section",
    )
    expect(
        loaded.presentation.grids.getValue(split).positions["bt"] == QsGridPosition(1, 0),
        "landscape fallback",
    )
    expect(store().initialize(0, cc, tiles, tiles), "initialize control centre")
    val initialized = store().load(0, cc)
    val count = writes.size
    expect(store().initialize(0, cc, tiles.reversed(), emptyList()), "repeat init")
    expect(writes.size == count && initialized == store().load(0, cc), "idempotent migration")
    expect(store().initialize(0, classic, tiles, tiles), "initialize Classic")
    val savedClassic = store().load(0, classic)
    expect(savedClassic.presentation.grids[qs] == null, "Classic has no controls zone")
    expect(
        savedClassic.presentation.grids[QsGridLayout.PORTRAIT_QS_TILES]?.order == tiles,
        "Classic seeds native order",
    )
    expect(
        listOf(QsGridLayout.PORTRAIT_QQS_TILES, QsGridLayout.SPLIT_SHADE_TILES).all {
            savedClassic.presentation.grids[it]?.order == null
        },
        "Classic's other panels follow its one list",
    )
    expect(store().load(0, cc) == initialized, "Classic does not rewrite wide spans")
    val savedGrid = initialized.presentation.grids.getValue(qs)
    expect(
        QsLayoutPolicy.items(cc, QsGridSection.CONTROLS, savedGrid, tiles, 3)
            .first { it.id == "control:media" }
            .span == QsSpan(3, 2),
        "narrow projection",
    )
    expect(
        QsLayoutPolicy.items(cc, QsGridSection.CONTROLS, savedGrid, tiles, 8)
            .first { it.id == "control:media" }
            .span == QsSpan(7, 2),
        "wide restore",
    )
    val tileGrid = initialized.presentation.grids.getValue(QsGridLayout.PORTRAIT_QS_TILES)
    expect(
        QsLayoutPolicy.items(cc, QsGridSection.TILES, tileGrid, listOf("bt"), 4).map { it.id } ==
            listOf("bt"),
        "unavailable tiles not rendered",
    )
    expect(store().load(0, cc) == initialized, "projection never writes")
    expect(store().initialize(10, cc, listOf("cell"), listOf("cell")), "second user init")
    expect(store().load(10, cc).presentation != initialized.presentation, "user isolation")
    expect(store().reset(savedClassic, listOf("cell"), emptyList()), "reset chosen model")
    expect(!store().save(savedClassic, savedClassic.presentation), "stale edit rejected")
    expect(store().load(0, cc) == initialized, "reset leaves other model")
    expect(db[currentKey] == "wifi,bt,flashlight", "Current storage untouched")
    expect(legacy.all { (key, value) -> db[0 to key] == value }, "legacy is read-only")
    expect(
        writes.all { it.second in setOf(QsLayoutStore.key(cc), QsLayoutStore.key(classic)) },
        "only model keys written",
    )
    expect(
        QsLayoutCodec.decode(QsLayoutCodec.encode(initialized.presentation)) ==
            initialized.presentation,
        "record roundtrip",
    )
    expect(QsLayoutCodec.decode("bad json") == null, "bad record fallback")
    expect(QsLayoutCodec.decode("{\"version\":2,\"grids\":{}}") == null, "unknown version")
    val malformed =
        QsLayoutCodec.decode(
            """{"version":1,"grids":{"PORTRAIT_QS_CONTROLS":{
        "order":["wifi","wifi",false,""],"spans":{"wifi":"99x2"},
        "positions":{"wifi":"-1:2"},"columns":-2,"rows":99}}}"""
        )!!
    expect(
        malformed.grids.getValue(qs) == QsSavedGrid(order = listOf("wifi")),
        "bad fields recovered",
    )
    val explicitEmpty = QsPresentation(mapOf(qs to QsSavedGrid(order = emptyList())))
    expect(
        QsLayoutCodec.decode(QsLayoutCodec.encode(explicitEmpty)) == explicitEmpty,
        "empty is distinct from absent",
    )
    val volume = QsControl.VOLUME.id
    val media = QsControl.MEDIA.id
    val ring = QsControlOptions(stream = QsVolumeStream.RING)
    val bare = QsControlOptions(artwork = false, navigation = false)
    val withOptions = initialized.presentation.copy(options = mapOf(volume to ring, media to bare))
    expect(
        QsLayoutCodec.decode(QsLayoutCodec.encode(withOptions)) == withOptions,
        "options roundtrip",
    )
    expect(
        "options" !in QsLayoutCodec.encode(initialized.presentation),
        "a record without options keeps its form",
    )
    expect(store().update(0, cc, emptyMap(), withOptions.options), "options update")
    expect(store().load(0, cc).presentation == withOptions, "options are saved beside the grids")
    val alarm = QsControlOptions(stream = QsVolumeStream.ALARM)
    expect(
        store().update(0, cc, emptyMap(), mapOf(volume to alarm)) &&
            store().load(0, cc).presentation.options == mapOf(volume to alarm, media to bare),
        "one item's options leave the others",
    )
    expect(
        store()
            .update(
                0,
                cc,
                emptyMap(),
                mapOf(
                    volume to QsControlOptions(stream = QsVolumeStream.RING, artwork = false),
                    media to QsControlOptions(stream = QsVolumeStream.RING, navigation = true),
                    "wifi" to ring,
                    QsControl.BRIGHTNESS.id to QsControlOptions(artwork = false),
                    "control:gone" to ring,
                ),
            ),
        "mixed options update",
    )
    val kept = store().load(0, cc).presentation.options
    expect(
        kept == mapOf(volume to ring, media to QsControlOptions(navigation = true)),
        "only what applies to an item is kept",
    )
    expect(
        store().update(0, cc, emptyMap(), kept.mapValues { QsControlOptions() }) &&
            store().load(0, cc).presentation.options.isEmpty(),
        "options at their defaults leave the record",
    )
    expect(
        store().update(0, cc, emptyMap(), withOptions.options) &&
            store().reset(store().load(0, cc), tiles, tiles) &&
            store().load(0, cc).presentation.options.isEmpty(),
        "reset clears options",
    )
    expect(
        store().update(0, classic, emptyMap(), withOptions.options) &&
            store().load(0, classic).presentation.options.isEmpty(),
        "Classic has no controls, so no options",
    )
    val badOptions =
        QsLayoutCodec.decode(
            """{"version":1,"grids":{},"options":{"control:volume":{"stream":"loud",
        "artwork":"no"},"x":5}}"""
        )!!
    expect(badOptions.options == mapOf(volume to QsControlOptions()), "bad options recovered")
    db[12 to QsLayoutStore.key(cc)] = "future format"
    expect(
        store().initialize(12, cc, tiles, tiles) &&
            db[12 to QsLayoutStore.key(cc)] == "future format",
        "initialization never replaces an existing record",
    )
}

private fun overflowPaging() {
    for (columns in 2..6) for (rows in 4..6) {
        val items =
            (0 until 40).map { index ->
                val control = QsControl.entries[index % QsControl.entries.size]
                QsLayoutItem("item$index", control.coerceSpan(QsSpan(4, 4), columns))
            }
        val pages = controlCentrePages(items, columns, rows)
        expect(pages.size > 1, "overflow creates pages")
        expect(pages.flatten().map { it.id }.toSet() == items.map { it.id }.toSet(), "no item lost")
        expect(pages.flatten().size == items.size, "no item duplicated")
        expect(pages.all { canFitQsGridItems(it, columns, rows) }, "every page fits its host")
        expect(controlCentrePages(items, columns, rows) == pages, "stable paging")
    }
    expect(controlCentrePages(emptyList(), 4, 6).isEmpty(), "empty grid has no page")
}

private fun sliderGestures() {
    val input = QsSliderGesture()
    expect(input.finish() == null, "no value invented on a press without a change")
    input.change(200f)
    expect(input.finish() == 200f, "tap commits requested value, not stale animated value")
    expect(input.finish() == null, "pointer-up and slider-end cannot commit twice")
    input.pointerDown = true
    input.change(120f)
    input.change(170f)
    expect(input.finish() == 170f, "drag/cancel commits the last requested value")
    input.pointerDown = false
    input.change(180f)
    expect(input.finish() == 180f, "accessibility/keyboard changes can finish without a pointer")
    expect(qsSliderHandleShift(0f, 500f, 45f, 15f) == 15f, "the handle stops at the track's start")
    expect(qsSliderHandleShift(500f, 500f, 45f, 15f) == -15f, "the handle stops at the track's end")
    expect(qsSliderHandleShift(250f, 500f, 45f, 15f) == 0f, "the handle centres on the value")
    expect(qsSliderHandleShift(10f, 500f, 45f, 15f) == 5f, "the handle leaves the limit gradually")
    expect(qsSliderHandleShift(0f, 500f, 15f, 15f) == 0f, "a handle the thumb's length stays put")
    expect(qsSliderHandleShift(0f, 500f, 10f, 15f) == 0f, "a shorter handle needs no shift")
    expect(qsSliderHandleShift(5f, 20f, 45f, 15f) == 10f, "a handle longer than the track fits")
}

private fun viewportPaging() {
    val controls =
        listOf(
            QsLayoutItem("wifi", QsSpan(2, 1), QsGridPosition(0, 0)),
            QsLayoutItem("bt", QsSpan(2, 1), QsGridPosition(2, 0)),
            QsLayoutItem("media", QsSpan(2, 2), QsGridPosition(0, 1)),
            QsLayoutItem("brightness", QsSpan(1, 2), QsGridPosition(2, 1)),
            QsLayoutItem("volume", QsSpan(1, 2), QsGridPosition(3, 1)),
            QsLayoutItem("ringer", QsSpan(2, 1), QsGridPosition(0, 3)),
            QsLayoutItem("style", QsSpan(2, 1), QsGridPosition(2, 3)),
        )
    val tiles = List(26) { QsLayoutItem("tile$it") }
    fun project(height: Int, items: List<QsLayoutItem> = controls, labelRow: Int = 309) =
        qsViewportPages(items, 4, tiles, 4, 6, 3, 242, labelRow, 45, 17, height)
    // Ace 3: 2611px viewport, 355px header clearance, 23px bottom padding.
    val fitted = project(2233)
    expect(fitted.controls.single() == controls, "normal viewport preserves pinned controls")
    expect(fitted.tileRows == 3, "normal viewport retains three tile rows")
    expect(fitted.heightPx == 2227, "budget includes label strips, both gaps and pager dots")
    expect(project(2188).tileRows == 2, "native extra gap previously caused an avoidable scroll")
    expect(project(2226).tileRows == 2, "even one pixel of overflow moves tiles to another page")
    expect(project(2233, labelRow = 375).tileRows == 2, "large text counts towards the viewport")
    expect(project(2233).tiles.flatten() == tiles, "paging never changes the saved tile order")
    val crowded = controls + List(12) { QsLayoutItem("extra$it", QsSpan(2, 2)) }
    for (height in 0..3000 step 17) {
        val result = project(height, crowded)
        expect(
            result.controls.flatten().map { it.id }.toSet() == crowded.map { it.id }.toSet(),
            "no control lost",
        )
        expect(result.controls.flatten().size == crowded.size, "no control duplicated")
        expect(result.tiles.flatten() == tiles, "all tiles remain reachable")
        val rows = result.controls.maxOf { qsGridRowCount(it, 4, result.controlRowLimit) }
        val measured =
            qsGridHeight(rows, 242, 45) +
                qsGridHeight(result.tileRows, 309, 45) +
                45 +
                (if (result.controls.size > 1) 62 else 0) +
                (if (result.tiles.size > 1) 62 else 0)
        expect(result.heightPx == measured, "all rendered chrome included")
        // The smallest legal layout is two control rows and one tile row, with both pagers.
        expect(height < 1007 || measured <= height, "a feasible viewport must not scroll")
    }
    val tall = listOf(QsLayoutItem("brightness", QsSpan(1, 4)))
    val small = project(300, tall)
    expect(
        small.controls.flatten() == tall,
        "short viewport does not shrink or drop a tall control",
    )
    expect(small.heightPx > 300, "unavoidable overflow remains accessible by scrolling")
    val empty = qsViewportPages(emptyList(), 4, emptyList(), 4, 6, 3, 242, 309, 45, 17, 0)
    expect(
        empty.heightPx == 0 && empty.controls.isEmpty() && empty.tiles.isEmpty(),
        "empty has no chrome",
    )
    val shared = qsViewportPages(controls, 4, tiles, 4, 5, 3, 242, 309, 45, 17, Int.MAX_VALUE, 6)
    expect(shared.tileRows == 2, "QQS and split retain their shared six-row ceiling")
    // The editor offers the rows the panel can show: as many as the live panel takes.
    for (host in QsHost.entries) {
        for (count in 0..crowded.size) {
            val placed = crowded.take(count)
            val limit = qsTileRowLimit(host, placed, 4)
            expect(limit in 1..QS_TILE_MAX_ROWS, "a row is always offered")
            if (host == QsHost.QS) {
                expect(limit == QS_TILE_MAX_ROWS, "expanded portrait keeps its own budget")
                continue
            }
            val live =
                qsViewportPages(
                    placed,
                    4,
                    tiles,
                    4,
                    qsControlRows(host, true),
                    QS_TILE_MAX_ROWS,
                    242,
                    309,
                    45,
                    17,
                    Int.MAX_VALUE,
                    QS_SHARED_MAX_ROWS,
                )
            expect(limit == live.tileRows, "the editor's rows match the top panel's")
        }
    }
    expect(qsTileRowLimit(QsHost.QQS, controls, 4) == 2, "four control rows leave two")
    expect(qsTileRowLimit(QsHost.QQS, emptyList(), 4) == 3, "no controls leave three")
    // Ace 3 landscape: 5 columns, 192px cells, 259px labelled tile rows, 903px of height.
    val landscape =
        listOf(
            QsLayoutItem("wifi", QsSpan(2, 1)),
            QsLayoutItem("bt", QsSpan(2, 1)),
            QsLayoutItem("brightness", QsSpan(1, 2)),
            QsLayoutItem("media", QsSpan(2, 2)),
            QsLayoutItem("volume", QsSpan(1, 2)),
        )
    fun pane(host: QsHost) =
        qsViewportPages(
            landscape,
            5,
            tiles,
            5,
            qsControlRows(host, true),
            2,
            192,
            259,
            45,
            17,
            qsViewportHeight(host, 903),
            6,
        )
    val fittedPane = pane(QsHost.QS)
    expect(
        fittedPane.controls.size == 2 && fittedPane.tileRows == 1,
        "a fitted pane splits the controls",
    )
    val splitPane = pane(QsHost.SPLIT_SHADE)
    expect(splitPane.controls == listOf(landscape), "the split shade never pages fitting controls")
    expect(splitPane.tileRows == 2, "the split shade keeps the saved tile rows and scrolls")
    expect(qsViewportHeight(QsHost.QS, 903) == 903, "expanded portrait keeps its one-swipe fit")
}

private fun landscapeHeader() {
    expect(qsLandscapeHeaderHeight(121, 2.8125f, 1f, true) == 90,
        "landscape reclaims the side-cutout reservation")
    expect(qsLandscapeHeaderHeight(121, 2.8125f, 1f, false) == 121,
        "portrait keeps its full cutout reservation")
    expect(qsLandscapeHeaderHeight(72, 2.8125f, 1f, true) == 72,
        "a naturally short header does not grow")
    expect(qsLandscapeHeaderHeight(121, 2.8125f, 2f, true) == 121,
        "large text keeps the native header space")
    for (normal in 24..240) for (scale in listOf(0.85f, 1f, 1.3f, 1.5f, 2f)) {
        val compact = qsLandscapeHeaderHeight(normal, 2.8125f, scale, true)
        expect(compact <= normal && compact > 0, "compact header stays within native bounds")
        expect(qsLandscapeHeaderHeight(normal, 2.8125f, scale, false) == normal,
            "portrait remains unchanged at every font scale")
    }
}
