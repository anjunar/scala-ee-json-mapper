package com.anjunar.scalaee.json.mapper.conformance.model.validated

import java.time.{Duration, Instant, LocalDate, LocalDateTime, LocalTime, MonthDay, OffsetDateTime, OffsetTime, Period, Year, YearMonth, ZonedDateTime}

import com.anjunar.scalaee.json.mapper.annotation.{JsonId, JsonProperty}
import com.anjunar.scalaee.property.{ListProperty, MapProperty, Property}
import com.anjunar.scalaee.validation.Valid
import com.anjunar.scalaee.validation.constraints.*

// J4's models (docs/ARCHITECTURE.md 10, 13.1): constraints read by Scala EE Validation through Reflection, as an
// application's are. Identities are numbers given by the scenarios, so that every platform prints the same log.

/** A validation group of its own (10.5). */
trait Strict

final class Customer:
  @JsonId val id = Property(0L)
  @NotBlank @Size(max = 40)
  val name = Property("")
  @JsonProperty("e_mail") @NotBlank @Email
  val email = Property("")
  @Size(max = 10, groups = Array(classOf[Strict]))
  val note = Property("")

final class OrderLine:
  @JsonId val id = Property(0L)
  @Min(1) @Max(99)
  val quantity = Property(1)
  val label    = Property("")

/** A value rebuilt from a document, never merged into (6.6). */
final case class Money(@PositiveOrZero amount: BigDecimal, @Size(min = 3, max = 3) currency: String)

final class Order:
  @JsonId val id = Property(0L)
  @NotBlank
  val number = Property("")
  /** No `@Valid`: finding 1 of 10.3. */
  val customer = Property[Option[Customer]](None)
  /** `@Valid`: findings 2 and 3 of 10.3. */
  @Valid @Size(max = 3)
  val lines = ListProperty[OrderLine]()
  @Valid
  val buyer = Property[Option[Customer]](None)
  @Each(Array(new NotBlank(), new Size(max = 8)))
  val tags  = ListProperty[String]()
  val total = Property(Money(BigDecimal(0), "EUR"))
  val note  = Property("")

/** A cross-property constraint (Val. 5.2): `to` after `from`. */
final class Booking:
  @JsonId val id = Property(0L)
  val from       = Property(0)
  @GreaterThan("from")
  val to = Property(1)

/** The constraints the table of Val. 9.5 maps into a schema (13.1), one or two per property. */
final class Catalogued(
    @NotNull var title: Option[String] = None,
    @Size(min = 2, max = 5) var code: String = "",
    @Range(min = 1, max = 10) var level: Int = 1,
    @Min(-5) @Max(5000000000L) var small: Int = 0,
    @DecimalMin(value = "0.5", inclusive = false) @DecimalMax("99.5") var price: BigDecimal = BigDecimal(1),
    @Positive var count: Long = 1L,
    @NegativeOrZero var debt: Double = 0.0,
    @Pattern(regexp = "[A-Z]{2}[0-9]+") var sku: String = "",
    @Pattern(regexp = "[a-z]+", flags = Array(Pattern.Flag.CASE_INSENSITIVE)) var word: String = "",
    @Email var contact: Option[String] = None,
    @URL var site: String = "",
    @UUID var ref: String = "",
    @AssertTrue var accepted: Boolean = false,
    @NotEmpty @Each(Array(new Size(max = 3))) var codes: List[String] = Nil,
    @Size(max = 4) @EachKey(Array(new Pattern(regexp = "[a-z]+"))) @EachValue(Array(new Min(0))) var scores: Map[String, Int] = Map.empty,
    @Size(min = 1) var tagsBy: Option[List[String]] = None,
    @GreaterThan("level") var cap: Int = 2,
    @Min(value = 1, groups = Array(classOf[Strict])) var strictOnly: Int = 0
)

/** Every `java.time` type of `scala-ee-json-mapper-time` (6.4, 13.1). */
final class Event(
    var at: Instant = Instant.EPOCH,
    var offset: OffsetDateTime = OffsetDateTime.parse("2026-01-01T00:00:00Z"),
    var zoned: ZonedDateTime = ZonedDateTime.parse("2026-01-01T00:00:00Z"),
    var local: LocalDateTime = LocalDateTime.parse("2026-01-01T00:00"),
    var day: LocalDate = LocalDate.parse("2026-01-01"),
    var time: LocalTime = LocalTime.MIDNIGHT,
    var offsetTime: OffsetTime = OffsetTime.parse("00:00Z"),
    var length: Duration = Duration.ZERO,
    var span: Period = Period.ZERO,
    var month: YearMonth = YearMonth.parse("2026-01"),
    var year: Year = Year.of(2026),
    var birthday: MonthDay = MonthDay.parse("--01-01"),
    var until: Option[LocalDate] = None,
    var holidays: List[LocalDate] = Nil
)
