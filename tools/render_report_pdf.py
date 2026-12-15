#!/usr/bin/env python3
"""Render docs/final-report.md as the CA2 submission PDF."""

from __future__ import annotations

import html
import re
from pathlib import Path

from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT, TA_RIGHT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import mm
from reportlab.platypus import (
    BaseDocTemplate,
    Frame,
    HRFlowable,
    KeepTogether,
    LongTable,
    NextPageTemplate,
    PageBreak,
    PageTemplate,
    Paragraph,
    Preformatted,
    Spacer,
    TableStyle,
)
from reportlab.platypus.tableofcontents import TableOfContents


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "docs" / "final-report.md"
OUTPUT = ROOT / "output" / "pdf" / "CA2_Team_Report_Dorm_Jukebox_v1.0.0.pdf"

INK = colors.HexColor("#172033")
ACCENT = colors.HexColor("#244A6B")
MUTED = colors.HexColor("#5C6675")
RULE = colors.HexColor("#B8C1CC")
TABLE_HEADER = colors.HexColor("#E5EBF1")
TABLE_ALT = colors.HexColor("#F6F8FA")


class ReportDocument(BaseDocTemplate):
    """Document template with a generated contents list and PDF outline."""

    def __init__(self, filename: str) -> None:
        super().__init__(
            filename,
            pagesize=A4,
            leftMargin=21 * mm,
            rightMargin=21 * mm,
            topMargin=22 * mm,
            bottomMargin=20 * mm,
            title="Dorm Jukebox CA2 - Final Report",
            author="WangZhenyang",
            subject="Software Development Tools CA2 final report",
        )
        frame = Frame(
            self.leftMargin,
            self.bottomMargin,
            self.width,
            self.height,
            id="body",
        )
        self.addPageTemplates(
            [
                PageTemplate(id="Cover", frames=frame, onPage=draw_cover),
                PageTemplate(id="Contents", frames=frame, onPage=draw_contents),
                PageTemplate(id="Content", frames=frame, onPage=draw_content),
            ]
        )
        self._heading_number = 0

    def afterFlowable(self, flowable: object) -> None:
        if not isinstance(flowable, Paragraph):
            return
        if flowable.style.name not in {"H1", "H2"}:
            return
        level = 0 if flowable.style.name == "H1" else 1
        text = flowable.getPlainText()
        self._heading_number += 1
        key = f"heading-{self._heading_number}"
        self.canv.bookmarkPage(key)
        self.canv.addOutlineEntry(text, key, level=level, closed=False)
        self.notify("TOCEntry", (level, text, self.page))


def draw_cover(canvas, doc: BaseDocTemplate) -> None:
    canvas.saveState()
    canvas.setFillColor(ACCENT)
    canvas.rect(0, A4[1] - 17 * mm, A4[0], 17 * mm, fill=1, stroke=0)
    canvas.setFont("Times-Roman", 9)
    canvas.setFillColor(MUTED)
    canvas.drawString(21 * mm, 13 * mm, "Software Development Tools - Continuous Assessment 2")
    canvas.restoreState()


def draw_contents(canvas, doc: BaseDocTemplate) -> None:
    canvas.saveState()
    canvas.setFont("Times-Roman", 9)
    canvas.setFillColor(MUTED)
    canvas.drawString(21 * mm, A4[1] - 13 * mm, "Dorm Jukebox CA2 - Final Report")
    canvas.drawRightString(A4[0] - 21 * mm, A4[1] - 13 * mm, "Contents")
    canvas.restoreState()


def draw_content(canvas, doc: BaseDocTemplate) -> None:
    canvas.saveState()
    canvas.setStrokeColor(RULE)
    canvas.setLineWidth(0.4)
    canvas.line(21 * mm, A4[1] - 15 * mm, A4[0] - 21 * mm, A4[1] - 15 * mm)
    canvas.setFont("Times-Roman", 8.5)
    canvas.setFillColor(MUTED)
    canvas.drawString(21 * mm, A4[1] - 12 * mm, "Dorm Jukebox CA2 - Final Report")
    canvas.drawRightString(A4[0] - 21 * mm, A4[1] - 12 * mm, "v1.0.0")
    canvas.line(21 * mm, 14 * mm, A4[0] - 21 * mm, 14 * mm)
    canvas.drawRightString(A4[0] - 21 * mm, 9 * mm, f"Page {doc.page}")
    canvas.restoreState()


def build_styles() -> dict[str, ParagraphStyle]:
    sample = getSampleStyleSheet()
    return {
        "Body": ParagraphStyle(
            "Body",
            parent=sample["BodyText"],
            fontName="Times-Roman",
            fontSize=10.3,
            leading=14.2,
            textColor=INK,
            spaceAfter=6,
            alignment=TA_LEFT,
        ),
        "H1": ParagraphStyle(
            "H1",
            parent=sample["Heading1"],
            fontName="Times-Bold",
            fontSize=16,
            leading=20,
            textColor=ACCENT,
            spaceBefore=12,
            spaceAfter=7,
            keepWithNext=True,
        ),
        "H2": ParagraphStyle(
            "H2",
            parent=sample["Heading2"],
            fontName="Times-Bold",
            fontSize=12.2,
            leading=15,
            textColor=INK,
            spaceBefore=9,
            spaceAfter=4,
            keepWithNext=True,
        ),
        "Bullet": ParagraphStyle(
            "Bullet",
            parent=sample["BodyText"],
            fontName="Times-Roman",
            fontSize=10.1,
            leading=13.8,
            textColor=INK,
            leftIndent=12,
            bulletIndent=3,
            spaceAfter=2.5,
        ),
        "Code": ParagraphStyle(
            "Code",
            parent=sample["Code"],
            fontName="Courier",
            fontSize=7.5,
            leading=9.5,
            textColor=INK,
            leftIndent=7,
            rightIndent=7,
            borderColor=RULE,
            borderWidth=0.5,
            borderPadding=6,
            backColor=colors.HexColor("#F4F6F8"),
            spaceBefore=3,
            spaceAfter=8,
        ),
        "Table": ParagraphStyle(
            "Table",
            parent=sample["BodyText"],
            fontName="Times-Roman",
            fontSize=8.3,
            leading=10.4,
            textColor=INK,
        ),
        "TableHead": ParagraphStyle(
            "TableHead",
            parent=sample["BodyText"],
            fontName="Times-Bold",
            fontSize=8.3,
            leading=10.4,
            textColor=INK,
        ),
        "TOC0": ParagraphStyle(
            "TOC0",
            parent=sample["BodyText"],
            fontName="Times-Bold",
            fontSize=11,
            leading=16,
            textColor=INK,
            leftIndent=0,
            firstLineIndent=0,
            spaceBefore=1,
        ),
        "TOC1": ParagraphStyle(
            "TOC1",
            parent=sample["BodyText"],
            fontName="Times-Roman",
            fontSize=9.4,
            leading=13,
            textColor=MUTED,
            leftIndent=14,
            spaceBefore=1,
            firstLineIndent=0,
        ),
        "ContentsTitle": ParagraphStyle(
            "ContentsTitle",
            parent=sample["Heading1"],
            fontName="Times-Bold",
            fontSize=16,
            leading=20,
            textColor=ACCENT,
            spaceBefore=12,
            spaceAfter=7,
            keepWithNext=True,
        ),
        "CoverTitle": ParagraphStyle(
            "CoverTitle",
            parent=sample["Title"],
            fontName="Times-Bold",
            fontSize=27,
            leading=32,
            textColor=INK,
            alignment=TA_LEFT,
            spaceAfter=10,
        ),
        "CoverSubtitle": ParagraphStyle(
            "CoverSubtitle",
            parent=sample["BodyText"],
            fontName="Times-Roman",
            fontSize=14,
            leading=19,
            textColor=ACCENT,
            alignment=TA_LEFT,
            spaceAfter=24,
        ),
        "CoverMeta": ParagraphStyle(
            "CoverMeta",
            parent=sample["BodyText"],
            fontName="Times-Roman",
            fontSize=10.5,
            leading=16,
            textColor=INK,
            alignment=TA_LEFT,
        ),
    }


def inline_markup(text: str) -> str:
    text = html.escape(text, quote=False)
    text = re.sub(
        r"&lt;(https?://[^&]+)&gt;",
        lambda m: f'<link href="{m.group(1)}" color="#244A6B">{m.group(1)}</link>',
        text,
    )
    text = re.sub(
        r"(?<![=\"'>])(https?://[^\s<]+)",
        lambda m: f'<link href="{m.group(1)}" color="#244A6B">{m.group(1)}</link>',
        text,
    )
    text = re.sub(
        r"`([^`]+)`",
        lambda m: f'<font name="Courier" size="8.8">{m.group(1)}</font>',
        text,
    )
    text = re.sub(r"\*\*([^*]+)\*\*", r"<b>\1</b>", text)
    return text


def is_table_separator(line: str) -> bool:
    cells = [cell.strip() for cell in line.strip().strip("|").split("|")]
    return bool(cells) and all(re.fullmatch(r":?-{3,}:?", cell) for cell in cells)


def parse_table(lines: list[str], styles: dict[str, ParagraphStyle]) -> KeepTogether:
    rows = []
    for raw in lines:
        cells = [cell.strip() for cell in raw.strip().strip("|").split("|")]
        if is_table_separator(raw):
            continue
        rows.append(cells)
    width = (A4[0] - 42 * mm)
    column_count = max(len(row) for row in rows)
    prepared = []
    for row_number, row in enumerate(rows):
        row += [""] * (column_count - len(row))
        style = styles["TableHead"] if row_number == 0 else styles["Table"]
        prepared.append([Paragraph(inline_markup(cell), style) for cell in row])
    table = LongTable(
        prepared,
        colWidths=[width / column_count] * column_count,
        repeatRows=1,
        hAlign="LEFT",
    )
    commands = [
        ("BACKGROUND", (0, 0), (-1, 0), TABLE_HEADER),
        ("TEXTCOLOR", (0, 0), (-1, -1), INK),
        ("GRID", (0, 0), (-1, -1), 0.35, RULE),
        ("VALIGN", (0, 0), (-1, -1), "TOP"),
        ("LEFTPADDING", (0, 0), (-1, -1), 4),
        ("RIGHTPADDING", (0, 0), (-1, -1), 4),
        ("TOPPADDING", (0, 0), (-1, -1), 4),
        ("BOTTOMPADDING", (0, 0), (-1, -1), 4),
    ]
    for row_number in range(2, len(prepared), 2):
        commands.append(("BACKGROUND", (0, row_number), (-1, row_number), TABLE_ALT))
    table.setStyle(TableStyle(commands))
    return KeepTogether(table)


def parse_list(lines: list[str], styles: dict[str, ParagraphStyle]) -> KeepTogether:
    items = []
    current = ""
    numbered = False
    number = 0
    for line in lines:
        numbered_match = re.match(r"^\d+\.\s+(.+)$", line)
        dashed = re.match(r"^-\s+(.+)$", line)
        if numbered_match or dashed:
            if current:
                bullet = f"{number}." if numbered else "-"
                items.append(
                    Paragraph(inline_markup(current), styles["Bullet"], bulletText=bullet)
                )
            current = (numbered_match or dashed).group(1).strip()
            numbered = bool(numbered_match)
            if numbered:
                number += 1
        elif line.startswith("  "):
            current += " " + line.strip()
        else:
            current += " " + line.strip()
    if current:
        bullet = f"{number}." if numbered else "-"
        items.append(Paragraph(inline_markup(current), styles["Bullet"], bulletText=bullet))
    return KeepTogether(items)


def markdown_story(styles: dict[str, ParagraphStyle]) -> list[object]:
    lines = SOURCE.read_text(encoding="utf-8").splitlines()
    start = lines.index("## Abstract")
    lines = lines[start:]
    story: list[object] = []
    index = 0
    while index < len(lines):
        line = lines[index]
        if not line.strip():
            index += 1
            continue
        if line.startswith("```"):
            index += 1
            code_lines = []
            while index < len(lines) and not lines[index].startswith("```"):
                code_lines.append(lines[index])
                index += 1
            story.append(Preformatted("\n".join(code_lines), styles["Code"]))
            index += 1
            continue
        if line.startswith("|"):
            table_lines = []
            while index < len(lines) and lines[index].startswith("|"):
                table_lines.append(lines[index])
                index += 1
            story.extend([parse_table(table_lines, styles), Spacer(1, 6)])
            continue
        if re.match(r"^(?:-|\d+\.)\s+", line):
            list_lines = []
            while index < len(lines) and (
                re.match(r"^(?:-|\d+\.)\s+", lines[index])
                or (lines[index].startswith("  ") and lines[index].strip())
            ):
                list_lines.append(lines[index])
                index += 1
            story.append(parse_list(list_lines, styles))
            continue
        if line.startswith("### "):
            story.append(Paragraph(inline_markup(line[4:]), styles["H2"]))
            index += 1
            continue
        if line.startswith("## "):
            story.append(Paragraph(inline_markup(line[3:]), styles["H1"]))
            index += 1
            continue
        paragraph_lines = [line.strip()]
        index += 1
        while index < len(lines):
            candidate = lines[index]
            if (
                not candidate.strip()
                or candidate.startswith(("# ", "## ", "### ", "```", "|"))
                or re.match(r"^(?:-|\d+\.)\s+", candidate)
            ):
                break
            paragraph_lines.append(candidate.strip())
            index += 1
        story.append(Paragraph(inline_markup(" ".join(paragraph_lines)), styles["Body"]))
    return story


def cover_story(styles: dict[str, ParagraphStyle]) -> list[object]:
    return [
        Spacer(1, 38 * mm),
        Paragraph("Dorm Jukebox", styles["CoverTitle"]),
        Paragraph("Service, CLI and automated release", styles["CoverSubtitle"]),
        HRFlowable(width="100%", thickness=1.2, color=ACCENT, spaceAfter=16),
        Paragraph("<b>Software Development Tools</b>", styles["CoverMeta"]),
        Paragraph("Continuous Assessment 2 - Final Report", styles["CoverMeta"]),
        Spacer(1, 24 * mm),
        Paragraph("<b>Team</b>", styles["CoverMeta"]),
        Paragraph("WangBoyi", styles["CoverMeta"]),
        Paragraph("WangZhenyang (Team Leader)", styles["CoverMeta"]),
        Paragraph("YangYawen", styles["CoverMeta"]),
        Spacer(1, 12 * mm),
        Paragraph("Report written by WangZhenyang", styles["CoverMeta"]),
        Spacer(1, 8 * mm),
        Paragraph("<b>Submission tag:</b> v1.0.0", styles["CoverMeta"]),
        Paragraph(
            '<b>Repository:</b> <link href="https://github.com/WaterCat9/dorm-jukebox-ca2" '
            'color="#244A6B">WaterCat9/dorm-jukebox-ca2</link>',
            styles["CoverMeta"],
        ),
        Paragraph("15 December 2026", styles["CoverMeta"]),
    ]


def main() -> None:
    styles = build_styles()
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    doc = ReportDocument(str(OUTPUT))
    toc = TableOfContents()
    toc.levelStyles = [styles["TOC0"], styles["TOC1"]]
    story = cover_story(styles)
    story.extend(
        [
            NextPageTemplate("Contents"),
            PageBreak(),
            Paragraph("Contents", styles["ContentsTitle"]),
            Spacer(1, 4),
            toc,
            NextPageTemplate("Content"),
            PageBreak(),
        ]
    )
    story.extend(markdown_story(styles))
    doc.multiBuild(story)
    print(OUTPUT)


if __name__ == "__main__":
    main()
