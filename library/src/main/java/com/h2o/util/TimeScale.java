package com.h2o.util;

import com.h2o.Globals;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.*;

public class TimeScale extends Scales {

	private static final long millisecondsInADay = 86400000L;
	private static DateFormat dfMDY = DateFormat.getDateInstance(DateFormat.MEDIUM, Globals.locale);
	private static DateFormat dfMY = new SimpleDateFormat("MMM yyyy");
	private static DateFormat dfY = new SimpleDateFormat("yyyy");

	private static SimpleDateFormat[] dateFormats = { new SimpleDateFormat("MMMM dd, yyyy"), new SimpleDateFormat("MMM d, yyyy"),
				new SimpleDateFormat("dd MMM yyyy"), new SimpleDateFormat("dd MMMM yyyy"),
				new SimpleDateFormat("M/d/yy"), new SimpleDateFormat("M/d/yyyy"),
				new SimpleDateFormat("dd.MM.yyyy"), new SimpleDateFormat("MMM-yyyy"),
				new SimpleDateFormat("MMM-yy"), new SimpleDateFormat("yyyy-M-d"),
				new SimpleDateFormat("M-d-yyyy"), new SimpleDateFormat("M-d-yy"),
				new SimpleDateFormat("yyyy-MMM"), new SimpleDateFormat("yyyy-M-d H:m:s"),
				new SimpleDateFormat("M-d-yy HH:mm"), new SimpleDateFormat("M-d-yyyy HH:mm"),
				new SimpleDateFormat("MM/dd/yyyy HH:mm:ss"), new SimpleDateFormat("M/d/yy"),
				new SimpleDateFormat("M/d/yyyy"), new SimpleDateFormat("MMMM d, yyyyy"),
				new SimpleDateFormat("MMM d, yyyyy"), new SimpleDateFormat("EEE MMM d HH:mm:ss z yyyy"),
				new SimpleDateFormat("MMM yyyy"), new SimpleDateFormat("MMMM yyyy"),
				new SimpleDateFormat("ddMMMyy"), new SimpleDateFormat("MMMM yyyy") };

		public static Date parseString(String string) {
			if (string == null || string.length() == 0)
				return null;

			for (int i = 0; i < dateFormats.length; i++) {
				try {
					Date date = dateFormats[i].parse(string);
					long time = date.getTime();
					/* restrict between 1653 and 2286 (to avoid turning things like phone numbers into dates) */
					if (time > -10000000000000L && time < 10000000000000L)
						return date;
				} catch (Exception e) {
					// try next format
				}
			}
			return null;
		}

		public static Date parseString(String string, SimpleDateFormat sdf) {
			if (string == null || string.length() == 0 || sdf == null)
				return null;
			try {
				return sdf.parse(string);
			} catch (Exception e) {
				return null;
			}
		}

		public static String formatYear(Date date) {
			if (date == null)
				return "";
			else
				return dfY.format(date);
		}

		public static String formatMonthYear(Date date) {
			if (date == null)
				return "";
			else
				return dfMY.format(date);
		}

		public static String formatMonthDayYear(Date date) {
			if (date == null)
				return "";
			else
				return dfMDY.format(date);
		}

		public static String formatDate(Date date, SimpleDateFormat sdf) {
			if (date == null || sdf == null)
				return "";
			else
				return sdf.format(date);
		}

		public static boolean isDays(String[] string) {
			SimpleDateFormat wksShort = new SimpleDateFormat("EEE");
			SimpleDateFormat wksLong = new SimpleDateFormat("EEEE");
			for (int i = 0; i < string.length; i++) {
				if (parseString(string[i], wksShort) == null && parseString(string[i], wksLong) == null)
					return false;
			}
			return true;
		}

		public static boolean isMonths(String[] string) {
			SimpleDateFormat monthsShort = new SimpleDateFormat("MMM");
			SimpleDateFormat monthsLong = new SimpleDateFormat("MMMM");
			for (int i = 0; i < string.length; i++) {
				if (parseString(string[i], monthsShort) == null && parseString(string[i], monthsLong) == null)
					return false;
				for (int j = 0; j < string[i].length(); j++) {
					if (!Character.isLetter(string[i].charAt(j)))
						return false;
				}
			}
			return true;
		}

		public static boolean isYears(String[] string) {
			double year;
			for (int i = 0; i < string.length; i++) {
				try {
					year = Double.valueOf(string[i]).doubleValue();
				} catch (NumberFormatException e) {
					return false;
				}
				if (year < 1000. || year > 3000.)
					return false;
			}
			return true;
		}

//		protected void compute() {
//			int nRows = table.getNumRows();
//			int nLabs = rowNames.length;
//			int initialTimePoint = table.getInitialYear();
//			scaleLimits[0] = 0;
//			scaleLimits[1] = nRows;
//				Date start = new Date(Long.MAX_VALUE);
//				Date end = new Date(Long.MIN_VALUE);
//				if (!table.isIndexVariable(col) && table.getUnits()[col].equals(Units.DATE)) {
//					for (int i = 0; i < nRows; i++) {
//						Date date = new Date((long) table.getRawDoubleValue(i, col) * 1000);
//						if (start.getTime() > date.getTime())
//							start = date;
//						if (end.getTime() < date.getTime())
//							end = date;
//
//					}
//				}
//				scaleLimits[0] = start.getTime() / 1000;
//				scaleLimits[1] = end.getTime() / 1000.;
//				if (start.getTime() < end.getTime()) {
//					GregorianCalendar calendar = new GregorianCalendar();
//					calendar.setTime(start);
//					int days = (int) DateUtilities.differenceInDays(start, end);
//					if (days < 30) {
//						clipDay(calendar);
//						Date first = calendar.getTime();
//						ticks(calendar, start, end, first, Calendar.DAY_OF_YEAR);
//					} else if (days < 1200) {
//						clipMonth(calendar);
//						Date first = calendar.getTime();
//						ticks(calendar, start, end, first, Calendar.MONTH);
//					} else {
//						clipYear(calendar);
//						Date first = calendar.getTime();
//						ticks(calendar, start, end, first, Calendar.YEAR);
//					}
//					scale01(true, false);
//				} else {
//					dataLimits[0] = table.getRawDoubleValue(0, col);
//					dataLimits[1] = table.getRawDoubleValue(nRows - 1, col);
//					findNiceScale();
//					computeIntervalScale(false);
//					scale01(false, false);
//				}
//			}
//
//		private void computeTickValues(int nTicks, double delta) {
//			tickLocations = new double[nTicks];
//			double x = 0;
//			for (int i = 0; i < nTicks; i++) {
//				tickLocations[i] = x;
//				x += delta;
//			}
//		}
//
//		private void clipYear(Calendar calendar) {
//			int month = calendar.get(Calendar.MONTH);
//			if (month > 0)
//				calendar.set(Calendar.YEAR, calendar.get(Calendar.YEAR) + 1);
//			calendar.set(Calendar.MONTH, 0);
//			calendar.set(Calendar.DAY_OF_MONTH, 1);
//			calendar.set(Calendar.HOUR_OF_DAY, 0);
//			calendar.set(Calendar.MINUTE, 0);
//			calendar.set(Calendar.SECOND, 0);
//			calendar.set(Calendar.MILLISECOND, 0);
//		}
//
//		private void clipMonth(Calendar calendar) {
//			int day = calendar.get(Calendar.DAY_OF_MONTH);
//			if (day > 0)
//				calendar.set(Calendar.MONTH, calendar.get(Calendar.MONTH) + 1);
//			calendar.set(Calendar.DAY_OF_MONTH, 1);
//			calendar.set(Calendar.HOUR_OF_DAY, 0);
//			calendar.set(Calendar.MINUTE, 0);
//			calendar.set(Calendar.SECOND, 0);
//			calendar.set(Calendar.MILLISECOND, 0);
//		}
//
//		private void clipDay(Calendar calendar) {
//			int hour = calendar.get(Calendar.HOUR_OF_DAY);
//			if (hour > 0)
//				calendar.set(Calendar.DAY_OF_MONTH, calendar.get(Calendar.DAY_OF_MONTH) + 1);
//			calendar.set(Calendar.HOUR_OF_DAY, 0);
//			calendar.set(Calendar.MINUTE, 0);
//			calendar.set(Calendar.SECOND, 0);
//			calendar.set(Calendar.MILLISECOND, 0);
//		}
//
//		private void ticks(GregorianCalendar calendar, Date start, Date end, Date first, int unit) {
//			int nTicks = chooseNumberOfTicks(calendar, start, end, first, unit);
//			tickLocations = new double[nTicks];
//			tickLabels = new String[nTicks];
//			calendar.setTime(first);
//			calendar.add(unit, 1);
//			Date next = calendar.getTime();
//			calendar.add(unit, -1);
//
//			double range = DateUtilities.differenceInSeconds(start, end);
//			double x = DateUtilities.differenceInSeconds(start, first) / range;
//			double delta = DateUtilities.differenceInSeconds(first, next) / range;
//			calendar.setTime(first);
//			for (int i = 0; i < nTicks; i++) {
//				Date date = calendar.getTime();
//				tickLocations[i] = x;
//				if (unit == Calendar.YEAR)
//					tickLabels[i] = DateUtilities.formatYear(date);
//				else if (unit == Calendar.MONTH)
//					tickLabels[i] = DateUtilities.formatMonthYear(date);
//				else
//					tickLabels[i] = DateUtilities.formatMonthDayYear(date);
//				calendar.add(unit, 1);
//				x += delta;
//			}
//		}
//
//		private int chooseNumberOfTicks(GregorianCalendar calendar, Date start, Date end, Date first, int unit) {
//			calendar.setTime(first);
//			calendar.add(unit, 1);
//			Date next = calendar.getTime();
//			calendar.add(unit, -1);
//			double range = DateUtilities.differenceInSeconds(start, end);
//			double x = DateUtilities.differenceInSeconds(start, first);
//			double delta = DateUtilities.differenceInSeconds(first, next);
//			int nTicks = 1 + (int) ((range - x) / delta);
//			return nTicks;
//		}
//	}
}
