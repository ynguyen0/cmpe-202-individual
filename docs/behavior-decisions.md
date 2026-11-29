# Behavior decisions

Status: accepted in step 4. Parsing, classification, and all three aggregators are implemented and tested through step 8, including sensor rounding and zero-count/empty-report data. JSON file generation and formatting remain for the output step.

## Numeric formatting and rounding

Follow the assignment's written rule over examples that retain `.0`: round sensor minimum, median, average, maximum, and population standard deviation to one decimal place, then remove a trailing `.0` when the rounded result is a whole number. Emit JSON numbers, never numeric strings. Counts and access decision times remain integers.

Use `RoundingMode.HALF_UP`: an exact halfway value rounds away from zero. Calculate using unrounded readings and round only the final statistics. For double-based results, use `BigDecimal.valueOf(result).setScale(1, RoundingMode.HALF_UP)` rather than `new BigDecimal(double)`. Strip trailing zeros and serialize in plain numeric form. Normalize a result rounded to zero as `0`, including negative zero.

Future output checks:

| Calculated result | JSON numeric token |
| --- | --- |
| `40.0` | `40` |
| `21.34` | `21.3` |
| `21.35` | `21.4` |
| `-21.35` | `-21.4` |
| `25.04` | `25` |
| `-0.04` | `0` |

Sensor aggregation converts each validated double with `BigDecimal.valueOf` and uses decimal arithmetic thereafter (`DECIMAL128` for division and square root). The rounding rule applies to the calculated value represented by the implementation; it does not recover arbitrary decimal precision already lost when parsing a double.

## Multiple matching categories

Classify each syntactically valid line exactly once, using the first **valid** match in this order:

1. Sensor reading
2. Device event
3. Access record

Required fields must also have valid values for a handler to match. If sensor fields are present but the reading is invalid, a valid device event on that same line may still match. Fields irrelevant to the selected category are ignored. If all handlers decline, skip the line silently. This precedence is a project decision because the assignment does not define overlapping categories.

Future classification checks:

- Valid sensor plus valid device fields produces only a sensor record.
- Invalid sensor reading plus valid device fields produces only a device event.
- Valid device plus valid access fields produces only a device event.
- No valid category produces no record and no diagnostic.

## Duplicate keys

Reject the entire line silently if any key appears more than once, even when the values are identical or the repeated key is otherwise unused. Detect duplicates during parsing, before values can be overwritten in the field map. This also applies to `ts` and extra keys.

Future parser checks: repeated `reading`, repeated `ts`, and repeated extra keys all fail parsing. Duplicate-key rejection takes precedence over classification fallback because the line is syntactically invalid.

## Special numeric values

A sensor reading must parse to a finite numeric value. Reject `NaN`, positive infinity, negative infinity, and a value whose conversion overflows to infinity. Such a reading makes the sensor classifier decline; another valid category may still match under the precedence rule above. Access `duration_ms` must parse as an integer, so these special values cannot qualify there either.

Future checks: `NaN`, `Infinity`, `-Infinity`, and `1e309` do not produce sensor records. Finite negative readings and zero remain valid.

## Zero counts and empty reports

- If at least one valid device event exists, `by_severity` includes `CRITICAL`, `ERROR`, `WARN`, and `INFO`, using `0` for unobserved levels. `by_device` contains only devices that have accepted events.
- For each door with accepted access records, `results` includes both `GRANTED` and `DENIED`, using `0` for an unobserved result. No denied users meeting the threshold means `flagged_users: []`.
- If a category has no accepted records, its entire report is `{}`. Do not produce an empty device envelope containing zero counts, or fabricate sensor/door entries.
- Always create all three JSON files, including when input is empty or all lines are rejected.

Future checks: one INFO event yields three zero severity counts; one granted access yields a zero denied count and an empty flagged-user list; zero records in each category yields three empty objects.

## Validation boundaries

Sensor names are unrestricted identifiers from the input, not an enumeration. Do not impose physical plausibility rules or reject negative readings. Do not add an unstated nonnegative rule for integer access durations. Validate the required fields and supported enum values without inventing domain constraints. Extra keys remain ignored unless they make the line syntactically malformed, including duplication.

These decisions should be copied or summarized in the final README and design PDF as appropriate, and verified by focused tests during the corresponding implementation steps.
