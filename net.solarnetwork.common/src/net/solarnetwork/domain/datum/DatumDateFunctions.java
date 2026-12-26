/* ==================================================================
 * DatumDateFunctions.java - 6/08/2024 1:27:07 pm
 *
 * Copyright 2024 SolarNetwork.net Dev Team
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License as
 * published by the Free Software Foundation; either version 2 of
 * the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston, MA
 * 02111-1307 USA
 * ==================================================================
 */

package net.solarnetwork.domain.datum;

import static java.lang.String.format;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.chrono.IsoChronology;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.time.temporal.Temporal;
import java.time.temporal.TemporalAdjuster;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.TemporalAmount;
import java.time.temporal.TemporalUnit;
import org.jspecify.annotations.Nullable;
import net.solarnetwork.util.DateUtils;

/**
 * API for datum-related date helper functions.
 *
 * @author matt
 * @version 1.8
 * @since 3.17
 */
public interface DatumDateFunctions {

	/**
	 * Parse a time zone ID into a zone instance.
	 *
	 * @param zoneId
	 *        the zone ID to parse, or {@code null} to resolve {@link #zone()}
	 * @return the zone, never {@code null}
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} cannot be parsed
	 */
	default ZoneId tz(@Nullable String zoneId) {
		return (zoneId != null ? DateUtils.tz(zoneId) : zone());
	}

	/**
	 * Get the clock that the "current time" functions such as
	 * {@link #timestamp()}, {@link #now()}, {@link #nowTz()}, {@link #today()},
	 * and {@link #startOfDay()} use.
	 *
	 * <p>
	 * This implementation returns {@link InstantSource#system()}.
	 * </p>
	 *
	 * @return the clock, never {@code null}
	 * @since 1.6
	 */
	default InstantSource clock() {
		return InstantSource.system();
	}

	/**
	 * Get the default time zone, that functions use when a time zone is not
	 * given or is {@code null}.
	 *
	 * <p>
	 * This implementation returns {@link ZoneId#systemDefault()}.
	 * </p>
	 *
	 * @return the default time zone, never {@code null}
	 * @since 1.8
	 */
	default ZoneId zone() {
		return ZoneId.systemDefault();
	}

	/**
	 * Get the local date right now in the {@link #zone() default time zone}.
	 *
	 * @return the local date
	 */
	default LocalDate today() {
		return today((ZoneId) null);
	}

	/**
	 * Get the local date right now in the given time zone.
	 *
	 * @param zoneId
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the local date
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} cannot be parsed
	 */
	default LocalDate today(@Nullable String zoneId) {
		return today(tz(zoneId));
	}

	/**
	 * Get the local date right now in the given time zone.
	 *
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the local date
	 */
	default LocalDate today(@Nullable ZoneId zone) {
		if ( zone == null ) {
			zone = zone();
		}
		return LocalDate.ofInstant(clock().instant(), zone);
	}

	/**
	 * Get the start of the current day in the {@link #zone() default time
	 * zone}.
	 *
	 * @return the date and time
	 * @since 1.4
	 */
	default ZonedDateTime startOfDay() {
		return startOfDay((ZoneId) null);
	}

	/**
	 * Get the start of the current day in a given time zone.
	 *
	 * @param zoneId
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the date and time
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} cannot be parsed
	 * @since 1.4
	 */
	default ZonedDateTime startOfDay(@Nullable String zoneId) {
		return startOfDay(tz(zoneId));
	}

	/**
	 * Get the start of the current day in a given time zone.
	 *
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the date and time
	 * @since 1.4
	 */
	default ZonedDateTime startOfDay(@Nullable ZoneId zone) {
		if ( zone == null ) {
			zone = zone();
		}
		return nowTz(zone).truncatedTo(ChronoUnit.DAYS);
	}

	/**
	 * Get the local date and time right now, in the {@link #zone() default time
	 * zone}.
	 *
	 * @return the local date and time
	 */
	default LocalDateTime now() {
		return now((ZoneId) null);
	}

	/**
	 * Get the local date and time right now in the given time zone.
	 *
	 * @param zoneId
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the local date and time
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} cannot be parsed
	 */
	default LocalDateTime now(@Nullable String zoneId) {
		return now(tz(zoneId));
	}

	/**
	 * Get the local date and time right now in the given time zone.
	 *
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the local date and time
	 */
	default LocalDateTime now(@Nullable ZoneId zone) {
		if ( zone == null ) {
			zone = zone();
		}
		return LocalDateTime.ofInstant(clock().instant(), zone);
	}

	/**
	 * Get the date and time right now in the {@link #zone() default time zone}.
	 *
	 * @return the date and time
	 */
	default ZonedDateTime nowTz() {
		return nowTz((ZoneId) null);
	}

	/**
	 * Get the date and time right now in a given time zone.
	 *
	 * @param zoneId
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the date and time
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} cannot be parsed
	 */
	default ZonedDateTime nowTz(@Nullable String zoneId) {
		return nowTz(tz(zoneId));
	}

	/**
	 * Get the date and time right now in a given time zone.
	 *
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the date and time
	 */
	default ZonedDateTime nowTz(@Nullable ZoneId zone) {
		if ( zone == null ) {
			zone = zone();
		}
		return ZonedDateTime.ofInstant(clock().instant(), zone);
	}

	/**
	 * Get the local date and time from a zoned date and time.
	 *
	 * @param date
	 *        the zoned date and time to extract from
	 * @return the local date and time
	 * @since 1.1
	 */
	default @Nullable LocalDateTime local(@Nullable ZonedDateTime date) {
		if ( date == null ) {
			return null;
		}
		return date.toLocalDateTime();
	}

	/**
	 * Get the local date from a zoned date and time.
	 *
	 * @param date
	 *        the zoned date and time to extract from
	 * @return the local date
	 * @since 1.1
	 */
	default @Nullable LocalDate localDate(@Nullable ZonedDateTime date) {
		if ( date == null ) {
			return null;
		}
		return date.toLocalDate();
	}

	/**
	 * Get the local time from a zoned date and time.
	 *
	 * @param date
	 *        the zoned date and time to extract from
	 * @return the local time
	 * @since 1.1
	 */
	default @Nullable LocalTime localTime(@Nullable ZonedDateTime date) {
		if ( date == null ) {
			return null;
		}
		return date.toLocalTime();
	}

	/**
	 * Get the date and time right now as an {@link Instant}.
	 *
	 * @return the instant
	 */
	default Instant timestamp() {
		return clock().instant();
	}

	/**
	 * Get an {@link Instant} from a millisecond epoch date.
	 *
	 * @param date
	 *        the millisecond epoch date
	 * @return the instant, or {@code null} if {@code date} is {@code null}
	 * @since 1.4
	 */
	default @Nullable Instant timestamp(@Nullable Long date) {
		if ( date == null ) {
			return null;
		}
		return Instant.ofEpochMilli(date);
	}

	/**
	 * Convert a {@link Temporal} into an {@link Instant} in the {@link #zone()
	 * default time zone}.
	 *
	 * @param date
	 *        the temporal to convert
	 * @return the converted instant, or {@code null} if {@code date} is
	 *         {@code null}
	 * @throws IllegalArgumentException
	 *         if the temporal type is not supported
	 */
	default @Nullable Instant timestamp(@Nullable Temporal date) {
		return DateUtils.timestamp(date, zone());
	}

	/**
	 * Convert a {@link Temporal} into an {@link Instant} in a given time zone.
	 *
	 * @param date
	 *        the temporal to convert
	 * @param zoneId
	 *        the zone ID to use
	 * @return the converted instant, or {@code null} if {@code date} is
	 *         {@code null}
	 * @throws IllegalArgumentException
	 *         if the temporal type is not supported or {@code zoneId} is not
	 *         valid
	 */
	default @Nullable Instant timestamp(@Nullable Temporal date, @Nullable String zoneId) {
		return DateUtils.timestamp(date, tz(zoneId));
	}

	/**
	 * Convert a {@link Temporal} into an {@link Instant} in a given time zone.
	 *
	 * @param date
	 *        the temporal to convert
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the converted instant, or {@code null} if {@code date} is
	 *         {@code null}
	 * @throws IllegalArgumentException
	 *         if the temporal type is not supported
	 */
	default @Nullable Instant timestamp(@Nullable Temporal date, @Nullable ZoneId zone) {
		return DateUtils.timestamp(date, zone != null ? zone : zone());
	}

	/**
	 * Convert a {@link Temporal} into a Unix epoch milliseconds value.
	 *
	 * @param date
	 *        the date to get the epoch milliseconds for
	 * @return the epoch milliseconds, or {@code null} if {@code date} is
	 *         {@code null}
	 * @throws IllegalArgumentException
	 *         if the temporal type is not supported
	 * @since 1.4
	 */
	default @Nullable Long epoch(@Nullable Temporal date) {
		Instant ts = timestamp(date);
		return (ts != null ? ts.toEpochMilli() : null);
	}

	/**
	 * Convert a {@link Temporal} into a Unix epoch seconds value.
	 *
	 * @param date
	 *        the date to get the epoch seconds for
	 * @return the epoch seconds, or {@code null} if {@code date} is
	 *         {@code null}
	 * @throws IllegalArgumentException
	 *         if the temporal type is not supported
	 * @since 1.4
	 */
	default @Nullable Long epochSecs(@Nullable Temporal date) {
		Instant ts = timestamp(date);
		return (ts != null ? ts.getEpochSecond() : null);
	}

	/**
	 * Create a {@link LocalDate} instance.
	 *
	 * @param year
	 *        the calendar year
	 * @param month
	 *        the calendar month (1-12)
	 * @param day
	 *        the calendar day-of-month (1-31)
	 * @return the local date, not null
	 * @throws IllegalArgumentException
	 *         if the value of any field is out of range, or if the day-of-month
	 *         is invalid for the month-year
	 */
	default LocalDate date(int year, int month, int day) {
		try {
			return LocalDate.of(year, month, day);
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(format("Cannot construct invalid date %d-%02d-%02d: %s",
					year, month, day, e.getMessage()));
		}
	}

	/**
	 * Create a {@link LocalDateTime} instance.
	 *
	 * @param year
	 *        the calendar year
	 * @param month
	 *        the calendar month (1-12)
	 * @param day
	 *        the calendar day-of-month (1-31)
	 * @param hour
	 *        the hour-of-day (0-23)
	 * @param minute
	 *        the minute-of-hour (0-59)
	 * @return the local date and time, not null
	 * @throws IllegalArgumentException
	 *         if the value of any field is out of range, or if the day-of-month
	 *         is invalid for the month-year
	 */
	default LocalDateTime date(int year, int month, int day, int hour, int minute) {
		try {
			return LocalDateTime.of(year, month, day, hour, minute);
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(
					format("Cannot construct invalid date %d-%02d-%02d %02d:%02d: %s", year, month, day,
							hour, minute, e.getMessage()));
		}
	}

	/**
	 * Create a {@link LocalDateTime} instance.
	 *
	 * @param year
	 *        the calendar year
	 * @param month
	 *        the calendar month (1-12)
	 * @param day
	 *        the calendar day-of-month (1-31)
	 * @param hour
	 *        the hour-of-day (0-23)
	 * @param minute
	 *        the minute-of-hour (0-59)
	 * @param second
	 *        the second-of-minute (0-59)
	 * @return the local date and time, not null
	 * @throws IllegalArgumentException
	 *         if the value of any field is out of range, or if the day-of-month
	 *         is invalid for the month-year
	 */
	default LocalDateTime date(int year, int month, int day, int hour, int minute, int second) {
		try {
			return LocalDateTime.of(year, month, day, hour, minute, second);
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(
					format("Cannot construct invalid date %d-%02d-%02d %02d:%02d:%02d: %s", year, month,
							day, hour, minute, second, e.getMessage()));
		}
	}

	/**
	 * Parse a {@link ChronoUnit} value.
	 *
	 * @param name
	 *        the value to case insensitively parse as a {@link ChronoUnit}
	 * @return the enum value, or {@code null} if {@code name} is {@code null}
	 * @throws IllegalArgumentException
	 *         if {@code name} is not valid
	 */
	default @Nullable TemporalUnit chronoUnit(@Nullable String name) {
		return DateUtils.chronoUnit(name);
	}

	/**
	 * Parse a temporal amount (period or duration).
	 *
	 * @param amount
	 *        the amount to add, in a form suitable for
	 *        {@link Period#parse(CharSequence)} or
	 *        {@link Duration#parse(CharSequence)}
	 * @return the parsed amount
	 * @throws IllegalArgumentException
	 *         if {@code amount} cannot be parsed as a {@link TemporalAmount}
	 */
	default TemporalAmount duration(String amount) {
		return DateUtils.duration(amount);
	}

	/**
	 * Truncate a date to a given unit.
	 *
	 * @param date
	 *        the date to truncate
	 * @param unit
	 *        the unit to truncate to
	 * @return the truncated date, or {@code date} if {@code date} or
	 *         {@code unit} is {@code null}
	 * @throws IllegalArgumentException
	 *         if the date cannot be truncated to the given unit, or the unit
	 *         cannot be parsed
	 * @see #chronoUnit(String)
	 * @see #dateTruncate(Temporal, TemporalUnit)
	 */
	default @Nullable Temporal dateTruncate(@Nullable Temporal date, @Nullable String unit) {
		return DateUtils.dateTruncate(date, unit);
	}

	/**
	 * Truncate a date to a given unit.
	 *
	 * @param date
	 *        the date to truncate
	 * @param unit
	 *        the unit to truncate to
	 * @return the truncated date, or {@code date} if {@code date} or
	 *         {@code unit} is {@code null}
	 * @throws IllegalArgumentException
	 *         if the date cannot be truncated to the given unit
	 */
	default @Nullable Temporal dateTruncate(@Nullable Temporal date, @Nullable TemporalUnit unit) {
		return DateUtils.dateTruncate(date, unit);
	}

	/**
	 * Round a date down by a given duration in the {@link #zone() default time
	 * zone}.
	 *
	 * @param date
	 *        the date to round down (backwards)
	 * @param duration
	 *        the period to floor the date within; must be a value supported by
	 *        {@link #duration(String)}
	 * @return the floored date, or {@code null} if {@code date} is {@code null}
	 * @throws IllegalArgumentException
	 *         if the date cannot be floored to the given duration, or the
	 *         duration cannot be parsed
	 * @see #duration(String)
	 * @see #dateFloor(Temporal, TemporalAmount, ZoneId)
	 * @since 1.4
	 */
	default @Nullable Temporal dateFloor(@Nullable Temporal date, String duration) {
		return dateFloor(date, duration(duration), zone());
	}

	/**
	 * Round a date down by a given duration in the {@link #zone() default time
	 * zone}.
	 *
	 * @param date
	 *        the date to round down (backwards)
	 * @param duration
	 *        the amount to floor the date within
	 * @return the floored date
	 * @throws IllegalArgumentException
	 *         if the date cannot be floored to the given duration
	 * @since 1.4
	 */
	default @Nullable Temporal dateFloor(@Nullable Temporal date, @Nullable TemporalAmount duration) {
		return DateUtils.dateFloor(date, duration, zone());
	}

	/**
	 * Round a date down by a given duration.
	 *
	 * @param date
	 *        the date to round down (backwards)
	 * @param duration
	 *        the period to floor the date within; must be a value supported by
	 *        {@link #duration(String)}
	 * @param zoneId
	 *        the ID of the zone to floor the date in; must be supported by
	 *        {@link #tz(String)}
	 * @return the floored date
	 * @throws IllegalArgumentException
	 *         if the date cannot be floored to the given duration, or the
	 *         duration cannot be parsed
	 * @see #tz(String)
	 * @see #duration(String)
	 * @see #dateFloor(Temporal, TemporalAmount, ZoneId)
	 * @since 1.4
	 */
	default @Nullable Temporal dateFloor(@Nullable Temporal date, String duration,
			@Nullable String zoneId) {
		return dateFloor(date, duration(duration), tz(zoneId));
	}

	/**
	 * Round a date down by a given duration.
	 *
	 * @param date
	 *        the date to round down (backwards)
	 * @param duration
	 *        the period to floor the date within; must be a value supported by
	 *        {@link #duration(String)}
	 * @param zone
	 *        the zone to floor the date in
	 * @return the floored date
	 * @throws IllegalArgumentException
	 *         if the date cannot be floored to the given duration, or the
	 *         duration cannot be parsed
	 * @see #duration(String)
	 * @see #dateFloor(Temporal, TemporalAmount, ZoneId)
	 * @since 1.4
	 */
	default @Nullable Temporal dateFloor(@Nullable Temporal date, String duration,
			@Nullable ZoneId zone) {
		return dateFloor(date, duration(duration), zone);
	}

	/**
	 * Round a date down by a given duration.
	 *
	 * @param date
	 *        the date to round down (backwards)
	 * @param duration
	 *        the period to floor the date within
	 * @param zoneId
	 *        the ID of the zone to floor the date in; must be supported by
	 *        {@link #tz(String)}
	 * @return the floored date, or {@code null} if {@code date} is
	 *         {@code null}, or {@code date} if {@code amount} is not a
	 *         supported amount type ({@link Period} or {@link Duration})
	 * @throws IllegalArgumentException
	 *         if the date cannot be floored to the given duration, or the
	 *         duration cannot be parsed
	 * @see #tz(String)
	 * @see #dateFloor(Temporal, TemporalAmount, ZoneId)
	 * @since 1.4
	 */
	default @Nullable Temporal dateFloor(@Nullable Temporal date, @Nullable TemporalAmount duration,
			@Nullable String zoneId) {
		return dateFloor(date, duration, tz(zoneId));
	}

	/**
	 * Round a date down by a given duration.
	 *
	 * @param date
	 *        the date to round down (backwards)
	 * @param duration
	 *        the amount to floor the date within
	 * @param zone
	 *        the zone to floor the date in
	 * @return the floored date, or {@code null} if {@code date} is
	 *         {@code null}, or {@code date} if {@code amount} is not a
	 *         supported amount type ({@link Period} or {@link Duration})
	 * @throws IllegalArgumentException
	 *         if the date cannot be floored to the given duration
	 * @since 1.4
	 */
	default @Nullable Temporal dateFloor(@Nullable Temporal date, @Nullable TemporalAmount duration,
			@Nullable ZoneId zone) {
		return DateUtils.dateFloor(date, duration, zone != null ? zone : zone());
	}

	/**
	 * Create a {@link ZonedDateTime} from a date in the {@link #zone() default
	 * time zone}.
	 *
	 * @param date
	 *        the date
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable LocalDate date) {
		return dateTz(date, zone());
	}

	/**
	 * Create a {@link ZonedDateTime} from a date.
	 *
	 * @param date
	 *        the date
	 * @param zoneId
	 *        the time zone
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} is not valid
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable LocalDate date, @Nullable String zoneId) {
		return dateTz(date, tz(zoneId));
	}

	/**
	 * Create a {@link ZonedDateTime} from a date.
	 *
	 * @param date
	 *        the date
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable LocalDate date, @Nullable ZoneId zone) {
		if ( date == null ) {
			return null;
		}
		if ( zone == null ) {
			zone = zone();
		}
		return date.atStartOfDay(zone);
	}

	/**
	 * Create a {@link ZonedDateTime} from a date in the {@link #zone() default
	 * time zone}.
	 *
	 * @param date
	 *        the date
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable LocalDateTime date) {
		if ( date == null ) {
			return null;
		}
		return date.atZone(zone());
	}

	/**
	 * Create a {@link ZonedDateTime} from a date.
	 *
	 * @param date
	 *        the date
	 * @param zoneId
	 *        the time zone
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} is not valid
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable LocalDateTime date, @Nullable String zoneId) {
		return dateTz(date, tz(zoneId));
	}

	/**
	 * Create a {@link ZonedDateTime} from a date.
	 *
	 * @param date
	 *        the date
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable LocalDateTime date, @Nullable ZoneId zone) {
		if ( date == null ) {
			return null;
		}
		if ( zone == null ) {
			zone = zone();
		}
		return date.atZone(zone);
	}

	/**
	 * Create a {@link ZonedDateTime} from a millisecond epoch date for the
	 * {@link #zone() default time zone}.
	 *
	 * @param date
	 *        the date
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 * @since 1.4
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable Long date) {
		return dateTz(timestamp(date), zone());
	}

	/**
	 * Create a {@link ZonedDateTime} from a millisecond epoch date.
	 *
	 * @param date
	 *        the date
	 * @param zoneId
	 *        the time zone
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} is not valid
	 * @since 1.4
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable Long date, @Nullable String zoneId) {
		return dateTz(timestamp(date), tz(zoneId));
	}

	/**
	 * Create a {@link ZonedDateTime} from a millisecond epoch date.
	 *
	 * @param date
	 *        the date
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 * @since 1.4
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable Long date, @Nullable ZoneId zone) {
		return dateTz(timestamp(date), zone);
	}

	/**
	 * Create a {@link ZonedDateTime} in the {@link #zone() default time zone}
	 * from an {@link Instant}.
	 *
	 * @param date
	 *        the date
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 * @since 1.4
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable Instant date) {
		return dateTz(date, zone());
	}

	/**
	 * Create a {@link ZonedDateTime} from an {@link Instant}.
	 *
	 * @param date
	 *        the date
	 * @param zoneId
	 *        the time zone
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 * @throws IllegalArgumentException
	 *         if {@code zoneId} is not valid
	 * @since 1.4
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable Instant date, @Nullable String zoneId) {
		return dateTz(date, tz(zoneId));
	}

	/**
	 * Create a {@link ZonedDateTime} from an {@link Instant}.
	 *
	 * @param date
	 *        the date
	 * @param zone
	 *        the time zone, or {@code null} to use {@link #zone()}
	 * @return the zoned date, or {@code null} if {@code date} is {@code null}
	 * @since 1.4
	 */
	default @Nullable ZonedDateTime dateTz(@Nullable Instant date, @Nullable ZoneId zone) {
		if ( date == null ) {
			return null;
		}
		if ( zone == null ) {
			zone = zone();
		}
		return date.atZone(zone);
	}

	/**
	 * Add an ISO 8601 period or duration to a date.
	 *
	 * @param date
	 *        the date to add to
	 * @param amount
	 *        the amount to add, in a form suitable for
	 *        {@link Period#parse(CharSequence)} or
	 *        {@link Duration#parse(CharSequence)}
	 * @return the new adjusted date
	 * @throws IllegalArgumentException
	 *         if {@code amount} cannot be parsed as a {@link TemporalAmount} or
	 *         {@code amount} cannot be added to {@code date}
	 * @see #duration(String)
	 */
	default @Nullable Temporal datePlus(@Nullable Temporal date, String amount) {
		return DateUtils.datePlus(date, amount);
	}

	/**
	 * Add an ISO 8601 period or duration to a date.
	 *
	 * @param date
	 *        the date to add to
	 * @param amount
	 *        the amount to add
	 * @return the new adjusted date
	 * @throws IllegalArgumentException
	 *         if {@code amount} cannot be added to {@code date}
	 * @see #duration(String)
	 */
	default @Nullable Temporal datePlus(@Nullable Temporal date, @Nullable TemporalAmount amount) {
		return DateUtils.datePlus(date, amount);
	}

	/**
	 * Add a chronological unit to a date.
	 *
	 * @param date
	 *        the date to add to
	 * @param amount
	 *        the amount to add
	 * @param unit
	 *        a {@link ChronoUnit} value for the time unit (case insensitive)
	 * @return the new adjusted date
	 * @throws IllegalArgumentException
	 *         if {@code unit} cannot be parsed as a {@link ChronoUnit}
	 */
	default @Nullable Temporal datePlus(@Nullable Temporal date, long amount, @Nullable String unit) {
		return DateUtils.datePlus(date, amount, unit);
	}

	/**
	 * Add a chronological unit to a date.
	 *
	 * @param date
	 *        the date to add to
	 * @param amount
	 *        the amount to add
	 * @param unit
	 *        the unit
	 * @return the new adjusted date, or {@code null} if {@code date} or
	 *         {@code unit} are {@code null}
	 * @throws IllegalArgumentException
	 *         if {@code unit} cannot be added to {@code date}
	 */
	default @Nullable Temporal datePlus(@Nullable Temporal date, long amount,
			@Nullable TemporalUnit unit) {
		return DateUtils.datePlus(date, amount, unit);
	}

	/**
	 * Parse a {@code YYYY-MM-DD} string into a local date object.
	 *
	 * @param value
	 *        the date string to parse, in {@code YYYY-MM-DD} form
	 * @return the parsed date, or {@code null} if {@code value} is {@code null}
	 *         or empty
	 * @throws IllegalArgumentException
	 *         if {@code value} cannot be parsed
	 * @since 1.2
	 */
	default @Nullable LocalDate date(@Nullable String value) {
		if ( value == null || value.isEmpty() ) {
			return null;
		}
		try {
			return DateUtils.parseLocalDate(value);
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(
					format("Cannot parse date from [%s], should be in YYYY-MM-DD form: %s", value,
							e.getMessage()));
		}
	}

	/**
	 * Parse a {@code HH:mm} string into a local time object.
	 *
	 * @param value
	 *        the time string to parse, in {@code HH:mm} form
	 * @return the parsed time, or {@code null} if {@code value} is {@code null}
	 *         or empty
	 * @throws IllegalArgumentException
	 *         if {@code value} cannot be parsed
	 * @since 1.2
	 */
	default @Nullable LocalTime time(@Nullable String value) {
		if ( value == null || value.isEmpty() ) {
			return null;
		}
		try {
			return DateUtils.parseLocalTime(value);
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(format(
					"Cannot parse time from [%s], should be in HH:mm form: %s", value, e.getMessage()));
		}
	}

	/**
	 * Parse an ISO-8601 timestamp.
	 *
	 * <p>
	 * This method handles input values that both include or omit a time zone
	 * offset. If a time zone offset is not provided in the input, then the
	 * {@link #zone() default time zone} will be used to get a final result.
	 * </p>
	 *
	 * @param value
	 *        the timestamp string to parse, in ISO-8601 form
	 * @return the parsed time, or {@code null} if {@code value} is {@code null}
	 *         or empty
	 * @throws IllegalArgumentException
	 *         if {@code value} cannot be parsed
	 * @since 1.2
	 */
	default @Nullable Instant timestamp(@Nullable String value) {
		if ( value == null || value.isEmpty() ) {
			return null;
		}
		try {
			ZonedDateTime dt = DateUtils.parseIsoTimestamp(value, zone());
			if ( dt == null ) {
				throw new DateTimeException("Failed to parse timestamp.");
			}
			return dt.toInstant();
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(
					format("Cannot parse timestamp from [%s], should be in YYYY-MM-DDTHH:mm:ss form: %s",
							value, e.getMessage()));
		}
	}

	/**
	 * Calculate the duration between two dates.
	 *
	 * <p>
	 * A {@link LocalDate} is treated as the start of its day.
	 * </p>
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @return the duration between the two dates, or {@code null} if either
	 *         argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 * @since 1.2
	 */
	default @Nullable Duration durationBetween(@Nullable Temporal date1, @Nullable Temporal date2) {
		if ( date1 == null || date2 == null ) {
			return null;
		}
		if ( date1 instanceof LocalDate ) {
			// try converting to something with time, at start of day
			date1 = ((LocalDate) date1).atStartOfDay();
		}
		if ( date2 instanceof LocalDate ) {
			// try converting to something with time, at start of day
			date2 = ((LocalDate) date2).atStartOfDay();
		}
		try {
			return Duration.between(date1, date2);
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(
					format("Cannot calculate the duration between [%s] and [%s]: %s", date1, date2,
							e.getMessage()));
		}
	}

	/**
	 * Calculate an amount of a given {@code ChronoUnit} between two dates.
	 *
	 * @param unit
	 *        the desired unit
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @return the number of {@code unit} units between the two dates, or
	 *         {@code 0} if either argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 * @since 1.2
	 */
	static long between(ChronoUnit unit, @Nullable Temporal date1, @Nullable Temporal date2) {
		if ( date1 == null || date2 == null ) {
			return 0;
		}
		if ( unit.isTimeBased() && date1 instanceof LocalDate ) {
			// try converting to something with time, at start of day
			date1 = ((LocalDate) date1).atStartOfDay();
		}
		if ( unit.isTimeBased() && date2 instanceof LocalDate ) {
			// try converting to something with time, at start of day
			date2 = ((LocalDate) date2).atStartOfDay();
		}
		try {
			return unit.between(date1, date2);
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(
					format("Cannot calculate number of %s between [%s] and [%s]: %s", unit, date1, date2,
							e.getMessage()));
		}
	}

	/**
	 * Calculate the number of seconds between two dates.
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @return the number of seconds between the two dates, or {@code 0} if
	 *         either argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 * @since 1.2
	 */
	default long secondsBetween(@Nullable Temporal date1, @Nullable Temporal date2) {
		return between(ChronoUnit.SECONDS, date1, date2);
	}

	/**
	 * Calculate the number of minutes between two dates.
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @return the number of minutes between the two dates, or {@code 0} if
	 *         either argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 * @since 1.2
	 */
	default long minutesBetween(@Nullable Temporal date1, @Nullable Temporal date2) {
		return between(ChronoUnit.MINUTES, date1, date2);
	}

	/**
	 * Calculate the number of hours between two dates.
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @return the number of hours between the two dates, or {@code 0} if either
	 *         argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 * @since 1.2
	 */
	default long hoursBetween(@Nullable Temporal date1, @Nullable Temporal date2) {
		return between(ChronoUnit.HOURS, date1, date2);
	}

	/**
	 * Calculate the number of days between two dates.
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @return the number of days between the two dates, or {@code 0} if either
	 *         argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 * @since 1.2
	 */
	default long daysBetween(@Nullable Temporal date1, @Nullable Temporal date2) {
		return between(ChronoUnit.DAYS, date1, date2);
	}

	/**
	 * Calculate the fractional number of months between two dates, with second
	 * resolution.
	 *
	 * <p>
	 * {@link Instant} dates are treated as dates in the {@link #zone() default
	 * time zone}.
	 * </p>
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @return the number of months between the two dates, or {@code 0} if
	 *         either argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 * @see #monthsBetween(Temporal, Temporal, ZoneId)
	 * @since 1.2
	 */
	default double monthsBetween(@Nullable Temporal date1, @Nullable Temporal date2) {
		return monthsBetween(date1, date2, null);
	}

	/**
	 * Calculate the fractional number of months between two dates, with second
	 * resolution.
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @param zone
	 *        the time zone to use for {@link Instant} dates, or {@code null} to
	 *        use {@link #zone()}
	 * @return the number of months between the two dates, or {@code 0} if
	 *         either argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated, such as between a
	 *         {@code LocalDate} and a {@code LocalDateTime}
	 * @since 1.7
	 */
	default double monthsBetween(@Nullable Temporal date1, @Nullable Temporal date2,
			@Nullable ZoneId zone) {
		return fractionalBetween(ChronoUnit.MONTHS, TemporalAdjusters.firstDayOfMonth(),
				TemporalAdjusters.firstDayOfNextMonth(), date1, date2, zone != null ? zone : zone());
	}

	/**
	 * Calculate the fractional number of years between two dates, with second
	 * resolution.
	 *
	 * <p>
	 * {@link Instant} dates are treated as dates in the {@link #zone() default
	 * time zone}.
	 * </p>
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @return the number of years between the two dates, or {@code 0} if either
	 *         argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 * @see #yearsBetween(Temporal, Temporal, ZoneId)
	 * @since 1.2
	 */
	default double yearsBetween(@Nullable Temporal date1, @Nullable Temporal date2) {
		return yearsBetween(date1, date2, null);
	}

	/**
	 * Calculate the fractional number of years between two dates, with second
	 * resolution.
	 *
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @param zone
	 *        the time zone to use for {@link Instant} dates, or {@code null} to
	 *        use {@link #zone()}
	 * @return the number of years between the two dates, or {@code 0} if either
	 *         argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated, such as between a
	 *         {@code LocalDate} and a {@code LocalDateTime}
	 * @since 1.7
	 */
	default double yearsBetween(@Nullable Temporal date1, @Nullable Temporal date2,
			@Nullable ZoneId zone) {
		return fractionalBetween(ChronoUnit.YEARS, TemporalAdjusters.firstDayOfYear(),
				TemporalAdjusters.firstDayOfNextYear(), date1, date2, zone != null ? zone : zone());
	}

	/**
	 * Calculate the fractional number of calendar units, such as months,
	 * between two dates, with second resolution.
	 *
	 * @param unit
	 *        the unit to count
	 * @param firstDay
	 *        the adjuster to the first day of the unit containing a date
	 * @param firstDayOfNext
	 *        the adjuster to the first day of the unit after a date
	 * @param date1
	 *        the first date
	 * @param date2
	 *        the second date
	 * @param zone
	 *        the time zone to use for {@link Instant} dates
	 * @return the number of units between the two dates, or {@code 0} if either
	 *         argument is {@code null}
	 * @throws IllegalArgumentException
	 *         if the duration cannot be calculated
	 */
	@SuppressWarnings("unchecked")
	private static double fractionalBetween(ChronoUnit unit, TemporalAdjuster firstDay,
			TemporalAdjuster firstDayOfNext, @Nullable Temporal date1, @Nullable Temporal date2,
			ZoneId zone) {
		if ( date1 == null || date2 == null ) {
			return 0.0;
		}

		long sign = 1;
		double f1 = 0.0;
		long wholeUnits = 0;
		double f2 = 0.0;

		try {
			Temporal from = atZone(date1, zone);
			Temporal to = atZone(date2, zone);

			if ( ((Comparable<Temporal>) from).compareTo(to) > 0 ) {
				// swap date order and negate result
				Temporal t = from;
				from = to;
				to = t;
				sign = -1;
			}

			// calculate starting fraction of first unit; unit boundaries start at midnight
			Temporal fromUnitStart = atStartOfDay(from.with(firstDay));
			Temporal fromNextUnitStart = atStartOfDay(from.with(firstDayOfNext));

			if ( ((Comparable<Temporal>) fromNextUnitStart).compareTo(to) > 0 ) {
				// within a single unit
				f1 = (double) between(ChronoUnit.SECONDS, from, to)
						/ (double) between(ChronoUnit.SECONDS, fromUnitStart, fromNextUnitStart);
			} else {
				f1 = (double) between(ChronoUnit.SECONDS, from, fromNextUnitStart)
						/ (double) between(ChronoUnit.SECONDS, fromUnitStart, fromNextUnitStart);

				Temporal toUnitStart = atStartOfDay(to.with(firstDay));

				// calculate whole units between unit boundaries
				wholeUnits = Math.max(fromNextUnitStart.until(toUnitStart, unit), 0);

				f2 = (double) between(ChronoUnit.SECONDS, toUnitStart, to)
						/ (double) between(ChronoUnit.SECONDS, toUnitStart,
								atStartOfDay(toUnitStart.with(firstDayOfNext)));
			}
		} catch ( DateTimeException | ClassCastException e ) {
			// such as dates of different types, or without a day
			throw new IllegalArgumentException(
					format("Cannot calculate number of %s between [%s] and [%s]: %s", unit, date1, date2,
							e.getMessage()));
		}

		return sign * (f1 + wholeUnits + f2);
	}

	/**
	 * Get an {@link Instant} as a date in a time zone.
	 *
	 * @param date
	 *        the date
	 * @param zone
	 *        the time zone
	 * @return {@code date} in {@code zone} if it is an {@code Instant},
	 *         otherwise {@code date}
	 */
	private static Temporal atZone(Temporal date, ZoneId zone) {
		return (date instanceof Instant ts ? ts.atZone(zone) : date);
	}

	/**
	 * Get a date at the start of its day, if it has a time component.
	 *
	 * @param date
	 *        the date
	 * @return the date at midnight, or {@code date} if it has no time component
	 */
	private static Temporal atStartOfDay(Temporal date) {
		return (date.isSupported(ChronoField.NANO_OF_DAY) ? date.with(ChronoField.NANO_OF_DAY, 0)
				: date);
	}

	/**
	 * Format a date using a pattern and the {@link #zone() default time zone}.
	 *
	 * @param date
	 *        the date to format
	 * @param pattern
	 *        the pattern, as supported by
	 *        {@link DateTimeFormatterBuilder#appendPattern(String)}
	 * @return the formatted date
	 * @throws IllegalArgumentException
	 *         if any error occurs formatting the date
	 * @since 1.3
	 * @see #formatDate(Temporal, String, ZoneId)
	 */
	default @Nullable String formatDate(@Nullable Temporal date, @Nullable String pattern) {
		return formatDate(date, pattern, null);
	}

	/**
	 * Format a date using a pattern and optional time zone.
	 *
	 * @param date
	 *        the date to format
	 * @param pattern
	 *        the pattern, as supported by
	 *        {@link DateTimeFormatterBuilder#appendPattern(String)}
	 * @param zone
	 *        the time zone to use, or {@code null} to use {@link #zone()}
	 * @return the formatted date
	 * @throws IllegalArgumentException
	 *         if any error occurs formatting the date
	 * @since 1.3
	 */
	default @Nullable String formatDate(@Nullable Temporal date, @Nullable String pattern,
			@Nullable ZoneId zone) {
		if ( date == null || pattern == null || pattern.isEmpty() ) {
			return null;
		}
		DateTimeFormatter fmt = DateTimeFormatter.ofPattern(pattern)
				.withChronology(IsoChronology.INSTANCE);
		fmt = fmt.withZone(zone != null ? zone : zone());
		try {
			return fmt.format(date);
		} catch ( DateTimeException e ) {
			throw new IllegalArgumentException(
					format("Cannot format date [%s] with pattern [%s] and zone [%s]: %s", date, pattern,
							zone, e.getMessage()));
		}
	}

}
