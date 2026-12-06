package com.anjunar.scalaee.json.mapper.time

import java.time.{DateTimeException, Duration, Instant, LocalDate, LocalDateTime, LocalTime, MonthDay, OffsetDateTime, OffsetTime, Period, Year, YearMonth, ZonedDateTime}
import java.time.format.DateTimeFormatter

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.json.mapper.spi.JsonCodec

// scala-ee-json-mapper-time (docs/ARCHITECTURE.md 4.1, 6.4, 13.1): the java.time types as ISO 8601 strings, on the JVM
// and, through scala-java-time, on Scala.js, where an application that reads or writes zones adds the time-zone
// database (scala-java-time-tzdb).
//
//   val mapper = JsonMapper.builder.access(access).javaTime().build()

extension (b: JsonMapper.Builder)
  /** Registers the codecs of [[JavaTime]] for their types (6.5). */
  def javaTime(): JsonMapper.Builder =
    b.codec[Instant](JavaTime.instant)
      .codec[OffsetDateTime](JavaTime.offsetDateTime)
      .codec[ZonedDateTime](JavaTime.zonedDateTime)
      .codec[LocalDateTime](JavaTime.localDateTime)
      .codec[LocalDate](JavaTime.localDate)
      .codec[LocalTime](JavaTime.localTime)
      .codec[OffsetTime](JavaTime.offsetTime)
      .codec[Duration](JavaTime.duration)
      .codec[Period](JavaTime.period)
      .codec[YearMonth](JavaTime.yearMonth)
      .codec[Year](JavaTime.year)
      .codec[MonthDay](JavaTime.monthDay)

/** The codecs of the `java.time` types (6.4): each writes the ISO 8601 form and reads it with the type's `parse`; text
  * that does not parse is the problem `invalid-value` at its path, with what was expected.
  *
  * The forms are the types' own `toString`, which the old mapper also wrote, but for three: the types with an offset
  * or a zone always write the seconds, so that `Instant` and `OffsetDateTime` are RFC 3339 date-times, the schema's
  * `date-time`; and a `LocalDateTime` or `LocalTime` keeps its seconds and fractions, which the old mapper cut to the
  * minute. Their schemas (13.1): `format` `date-time` (`Instant`, `OffsetDateTime`), `date`, `time` (`OffsetTime`) and
  * `duration` (`Duration`, `Period`); a `pattern` for the forms JSON Schema has no format for.
  */
object JavaTime:
  private final class Codec[T](what: String, example: String, show: T => String, read: String => T, schemaFields: (String, Json)*)
      extends JsonCodec[T]:
    def encode(value: T): Json = Json.Str(show(value))
    def decode(json: Json): Either[String, T] = json match
      case Json.Str(s) =>
        try Right(read(s))
        catch case _: DateTimeException => Left(s"expected $what in ISO 8601 form, such as $example")
      case _ => Left(s"expected $what in ISO 8601 form, a string such as $example")
    override val schema: Json     = new Json.Obj(("type" -> Json.Str("string")) +: schemaFields.toVector)
    override def toString: String = s"JavaTime($what)"

  private def format(f: String): (String, Json)  = "format" -> Json.Str(f)
  private def pattern(p: String): (String, Json) = "pattern" -> Json.Str(p)

  private def readYear(s: String): Year =
    if !s.matches("-?[0-9]{1,9}") then throw new DateTimeException(s"not a year: $s")
    Year.of(Integer.parseInt(s))

  private val date     = "-?[0-9]{4,}-[0-9]{2}-[0-9]{2}"
  private val time     = "[0-9]{2}:[0-9]{2}(:[0-9]{2}(\\.[0-9]{1,9})?)?"

  val instant: JsonCodec[Instant] =
    new Codec[Instant]("an instant", "2026-12-06T10:15:30Z", _.toString, Instant.parse, format("date-time"))
  val offsetDateTime: JsonCodec[OffsetDateTime] =
    new Codec[OffsetDateTime]("a date-time with an offset", "2026-12-06T11:15:30+01:00",
      DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(_), OffsetDateTime.parse, format("date-time"))
  val zonedDateTime: JsonCodec[ZonedDateTime] =
    new Codec[ZonedDateTime]("a date-time with a zone", "2026-12-06T11:15:30+01:00[Europe/Berlin]",
      DateTimeFormatter.ISO_ZONED_DATE_TIME.format(_), ZonedDateTime.parse)
  val localDateTime: JsonCodec[LocalDateTime] =
    new Codec[LocalDateTime]("a local date-time", "2026-12-06T11:15", _.toString, LocalDateTime.parse, pattern(s"^${date}T$time$$"))
  val localDate: JsonCodec[LocalDate] =
    new Codec[LocalDate]("a date", "2026-12-06", _.toString, LocalDate.parse, format("date"))
  val localTime: JsonCodec[LocalTime] =
    new Codec[LocalTime]("a local time", "11:15", _.toString, LocalTime.parse, pattern(s"^$time$$"))
  val offsetTime: JsonCodec[OffsetTime] =
    new Codec[OffsetTime]("a time with an offset", "11:15:30+01:00", DateTimeFormatter.ISO_OFFSET_TIME.format(_), OffsetTime.parse, format("time"))
  val duration: JsonCodec[Duration] =
    new Codec[Duration]("a duration", "PT1H30M", _.toString, Duration.parse, format("duration"))
  val period: JsonCodec[Period] =
    new Codec[Period]("a period", "P1Y2M3D", _.toString, Period.parse, format("duration"))
  val yearMonth: JsonCodec[YearMonth] =
    new Codec[YearMonth]("a year and month", "2026-12", _.toString, YearMonth.parse, pattern("^-?[0-9]{4,}-[0-9]{2}$"))
  /** A year's form is its number, as `Year.toString` writes it. It is read here and not with `Year.parse`, which on the
    * JVM reads any number of digits and a `+`, and on Scala.js (scala-java-time) only four digits and more: up to nine
    * digits, as many as a `Year` has, and an optional `-`, the same on every platform.
    */
  val year: JsonCodec[Year] =
    new Codec[Year]("a year", "2026", _.toString, readYear, pattern("^-?[0-9]{1,9}$"))
  val monthDay: JsonCodec[MonthDay] =
    new Codec[MonthDay]("a month and day", "--12-06", _.toString, MonthDay.parse, pattern("^--[0-9]{2}-[0-9]{2}$"))
