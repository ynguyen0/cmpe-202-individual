"""Build design-generated.pdf from this prose source and the adjacent rendered UML SVGs.
The separately formatted submission is design.pdf; this script preserves it.

Documentation-only dependencies: reportlab, svglib, pypdf.
Regenerate SVGs with PlantUML: java -jar plantuml.jar -tsvg class-diagram.puml
Rename orchestration.svg, classification.svg, aggregation.svg to uml-*.svg.
Run this script from any directory. Application builds do not require Python.
"""
from io import BytesIO
from pathlib import Path

from reportlab.lib import colors
from reportlab.lib.pagesizes import letter
from reportlab.lib.styles import getSampleStyleSheet, ParagraphStyle
from reportlab.platypus import SimpleDocTemplate, Paragraph, Spacer, PageBreak
from reportlab.pdfgen import canvas
from reportlab.graphics import renderPDF
from svglib.svglib import svg2rlg
from pypdf import PdfReader, PdfWriter

ROOT = Path(__file__).resolve().parent
styles = getSampleStyleSheet()
styles.add(ParagraphStyle('Body', fontName='Helvetica', fontSize=10, leading=13.5, spaceAfter=8))
styles['Title'].textColor = colors.HexColor('#183950')
styles['Heading2'].textColor = colors.HexColor('#183950')
styles['Heading2'].spaceBefore = 12
story = []
def title(text):
    story.append(Paragraph(text, styles['Title']))
def heading(text):
    story.append(Paragraph(text, styles['Heading2']))
def body(text):
    story.append(Paragraph(text, styles['Body']))
def footer(c, doc):
    c.setFont('Helvetica', 8)
    c.setFillColor(colors.HexColor('#526372'))
    c.drawString(48, 28, 'CMPE 202 | Event Stream Analyzer | Implementation design')
    c.drawRightString(564, 28, str(doc.page))

title('Event Stream Analyzer')
body('Ynha Nguyen | CMPE 202, Sec 04 | Nov 29, 2026 | Java 17+')
heading('Problem statement')
body('Building systems produce mixed text records: measurements, device alerts, and door access attempts. '
     'Reading them manually makes it difficult to see measurement ranges, recurring alerts, or repeated access denials. '
     'This application reads a local file, recognizes valid records, and summarizes each category in a separate JSON report. '
     'A damaged line must not prevent later records from being processed. New record categories and input/output formats '
     'must fit into the same processing pipeline.')
heading('Responsibilities and flow')
body('<b>AnalyzerApplication</b> parses CliOptions, creates fresh dependencies, registers typed aggregator bindings, '
     'and constructs AnalyzerRunner. The runner skips lines with UTF-8 encoding errors, calls LineParser, then '
     'RecordClassifier, and passes accepted EventRecord values to RecordDispatcher. After input closes, it collects '
     'each Aggregator snapshot and invokes the configured ReportWriter list.')
body('<b>KeyValueLineParser</b> scans quoted and unquoted fields. The classification chain validates required fields and '
     'produces immutable SensorReading, DeviceEvent, or AccessRecord values. Models enforce nonnull fields; sensor '
     'models also enforce finite readings. Severity and AccessResult are enums. Parsing, classification, statistics, '
     'and file serialization are separate responsibilities.')
body('<b>RecordDispatcher</b> stores a Consumer per runtime class. Its generic register(Class&lt;T&gt;, Aggregator&lt;T&gt;) '
     'binding uses Class.cast before accept. Duplicate registrations and unregistered record types are configuration '
     'errors. No category-specific switch is needed in the runner.')
heading('Statistics and report boundaries')
body('SensorAggregator groups by arbitrary sensor names and retains readings for sorting. Median selects the middle '
     'value, or averages two middle values for even N. Population deviation is sqrt(sum((x - mean)^2) / N). Validated '
     'doubles are converted with BigDecimal.valueOf. The mean divides directly to one decimal place, and a scaled '
     'integer square root locates the standard deviation’s rounding boundary. Final values use HALF_UP and whole '
     'numbers omit .0.')
body('DeviceAggregator counts global severities and per-device severities. The most frequent severity wins; ties use '
     'CRITICAL &gt; ERROR &gt; WARN &gt; INFO. AccessAggregator groups by door, counts results and denied users, and retains '
     'durations for nearest-rank p50/p90/p99: sorted index ceil(p / 100 * N) - 1. At least three denials on the same '
     'door flags a user. Granted attempts do not contribute.')
story.append(PageBreak())

title('Pattern selection and consequences')
heading('1. Strategy: parsing and output')
body('<b>Where:</b> LineParser is the input strategy, implemented by KeyValueLineParser. ReportWriter is the output '
     'strategy, implemented by JsonReportWriter. AnalyzerRunner receives a parser and a list of writers through its '
     'constructor. The runner consumes their interfaces rather than tokenizer or Jackson details.')
body('<b>Why it fits:</b> placing tokenization and Jackson calls directly inside the reading loop would save a few '
     'classes, but each new format would require editing orchestration. The assignment explicitly anticipates new '
     'formats. These two stable boundaries allow a parser or writer to be substituted without changing classification '
     'or statistical logic. No dependency-injection framework is necessary.')
body('<b>Benefits:</b> format-specific code has focused tests; alternate parsers preserve the field-map contract; '
     'multiple writers consume the same calculated snapshots. File serialization does not recompute statistics.')
body('<b>Drawbacks:</b> interfaces and explicit wiring add indirection. All parsers must map their format into string '
     'fields. Report data is a generic map/list/number/string tree, so it has weaker compile-time schema guarantees '
     'than dedicated DTOs. Schema tests catch mistakes, and CSV must explicitly flatten nested JSON-shaped data.')
heading('2. Chain of Responsibility: classification')
body('<b>Where:</b> ClassificationChain implements RecordClassifier and owns an immutable ordered list of '
     'RecordClassifier handlers. SensorRecordClassifier, DeviceRecordClassifier, and AccessRecordClassifier each '
     'attempt one category. A handler returns Optional.empty() to decline; the first successful handler ends traversal. '
     'standard() configures sensor, then device, then access.')
body('<b>Why it fits:</b> a central if/else classifier would be shorter today, but it would grow whenever a record type '
     'is added. The chain lets a new handler participate through registration. A list-based chain avoids mutable next '
     'pointers while preserving the handle-or-pass behavior of the pattern.')
body('<b>Benefits:</b> category validation is isolated and independently testable. Invalid earlier candidates can fall '
     'through to later valid categories. Existing handlers and traversal remain reusable for new record categories.')
body('<b>Drawbacks:</b> ordering affects overlapping matches, so precedence is part of the documented contract and is '
     'covered by regression tests. Each line may visit every handler. There are more classes and delegation calls '
     'than in a single conditional method.')
heading('Shared design costs')
body('Input is read incrementally, but exact medians and percentiles retain values: memory is proportional to retained '
     'sensor readings and access durations. Each group is sorted at snapshot time. Report copies the outer map; '
     'aggregators freeze nested values and detach snapshots from future updates. JSON writes replace existing files '
     'one at a time, so the three-file output is not transactional.')
story.append(PageBreak())

title('Extensibility and verification')
heading('Concrete extension scenarios')
body('These scenarios are design proposals, not implemented features. Changes are limited to new implementations and '
     'composition/setup; existing parsing, chain traversal, routing, and statistical logic remain reusable.')
body('<b>Network logs:</b> add NetworkLog implementing EventRecord, NetworkLogClassifier implementing RecordClassifier, '
     'and NetworkLogAggregator implementing Aggregator&lt;NetworkLog&gt;. Define its report schema in a new '
     'NetworkLogReport value model that exposes a map for the existing Report wrapper, named network. The hypothetical '
     'fields are bytes_in, bytes_out, and interface; exact aggregation rules would need to be specified. In '
     'AnalyzerApplication, supply an explicit ClassificationChain list containing the new handler, register its '
     'class/aggregator with RecordDispatcher, and include that same aggregator in the runner snapshot list. '
     'ClassificationChain.standard() need not change. JsonReportWriter already handles the new report name and data.')
body('<b>JSON Lines:</b> add JsonLinesParser implementing LineParser using Jackson, converting supported scalar values '
     'to the same string-field representation and declining malformed lines. Define duplicate-key detection and '
     'unsupported nested-value behavior explicitly. Select this parser in AnalyzerApplication; change CliOptions only '
     'if users need a format-selection flag. Existing classifiers and aggregators receive the same field maps.')
body('<b>CSV alongside JSON:</b> add CsvReportWriter implementing ReportWriter and register both writers in '
     'AnalyzerApplication. Define stable headers, quoting, and table layouts: one sensor row per sensor, severity '
     'and device tables, and per-door decision/result rows with flagged users in a separate table. Dispatch report '
     'names through CSV layout handlers registered in the writer so new report types can add a layout. The runner '
     'already invokes every configured writer with the same snapshots; no runner or JsonReportWriter logic changes.')
heading('Accepted assumptions and failures')
body('Syntactically valid overlapping records use the first valid category. Duplicate keys invalidate the entire '
     'line, including timestamps and extra keys. NaN, infinity, and overflow to infinity cannot form sensor records. '
     'Negative readings and signed long durations are allowed. Sensor names have no fixed enumeration. Timestamps '
     'are not validated or used in aggregation. Explicitly quoted empty strings are syntactically accepted.')
body('Nonempty device reports include all four severity counts; each access door includes both result counts and '
     'an empty flagged-user list when appropriate. A category without records produces {}. All three JSON files are '
     'created with two-space indentation. main exits 0 for success, 2 for argument errors, and 1 for I/O failures. '
     'Expected malformed-line failures are silent; configuration defects are not swallowed.')
heading('Evidence and reproducibility')
body('mvn clean verify runs 146 unit/component cases and 3 packaged-JAR cases. The exact '
     'assignment sample accepts 3 sensors, 4 device events, and 5 access records, skipping 2 lines. Independent '
     'expected JSON verifies every report, including user-42 flagged on door-A. README.md and '
     'docs/test-verification.md give commands and calculations. The next three UML sheets match the implemented '
     'class names and contracts; omitted items are private helpers and third-party internals.')

text_pdf = BytesIO()
SimpleDocTemplate(text_pdf, pagesize=letter, leftMargin=48, rightMargin=48,
                  topMargin=42, bottomMargin=44, title='Event Stream Analyzer - Design').build(
                      story, onFirstPage=footer, onLaterPages=footer)
writer = PdfWriter()
writer.append(PdfReader(text_pdf))
assert len(writer.pages) == 3, f'Unexpected text overflow: {len(writer.pages)} pages'
for number, name in enumerate(['orchestration', 'classification', 'aggregation'], start=4):
    drawing = svg2rlg(str(ROOT / f'uml-{name}.svg'))
    # Keep UML lettering near its natural point size on landscape foldout sheets.
    scale = 0.85
    width = max(792, drawing.width * scale + 64)
    height = max(612, drawing.height * scale + 100)
    drawing.scale(scale, scale)
    page = BytesIO()
    c = canvas.Canvas(page, pagesize=(width, height))
    c.setFont('Helvetica-Bold', 15)
    c.drawString(32, height - 28, f'Class diagram | {name.capitalize()}')
    renderPDF.draw(drawing, c, 32, height - 58 - drawing.height * scale)
    c.setFont('Helvetica', 9)
    c.drawString(32, 20, 'UML: dashed hollow triangle = realization; diamond = aggregation/composition; arrow = association/dependency.')
    c.drawRightString(width - 32, 20, str(number))
    c.showPage()
    c.save()
    writer.append(PdfReader(page))
writer.add_metadata({'/Title': 'Event Stream Analyzer - Design', '/Subject': 'Architecture, design patterns, UML, and extensibility'})
with (ROOT / 'design-generated.pdf').open('wb') as output:
    writer.write(output)
print(f'Created {ROOT / "design-generated.pdf"}: {len(writer.pages)} pages')
