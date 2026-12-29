/* ==================================================================
 * MapPathMatcher.java - 27/11/2020 7:55:21 am
 *
 * Copyright 2020 SolarNetwork.net Dev Team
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

package net.solarnetwork.util;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import net.solarnetwork.util.SearchFilter.CompareOperator;
import net.solarnetwork.util.SearchFilter.LogicOperator;

/**
 * Match search filter against a nested map using paths for filter keys.
 *
 * <p>
 * This utility tries to match a {@link SearchFilter} against a {@link Map}, by
 * treating each search filter key (the left-hand side of each filter
 * comparison) like a URL path that corresponds to an entry in the map. Each
 * path segment represents a map, possibly nested with the root map.
 *
 * <p>
 * For example, given this JSON representation of a nested map structure:
 * </p>
 *
 * <pre>
 * <code>{
 *     "foo": {
 *         "bar": 1,
 *         "bim": "bam"
 *     },
 *     "pow": 2
 * }</code>
 * </pre>
 *
 * <p>
 * then the filters <code>(/foo/bar=1)</code> and <code>(/foo/bim=bam)</code>
 * and <code>(/pow=2)</code> and <code>(&amp;(/foo/bar=1)(/pow&lt;5))</code>
 * would match while <code>(/foo/bar&gt;1)</code> and <code>(/foo/bim=no)</code>
 * and <code>(|(/foo/bar&gt;1)(/pow&gt;2))</code> would not.
 * </p>
 *
 * <p>
 * Property values are compared with filter values like this:
 * </p>
 *
 * <ul>
 * <li>An equal comparison matches the same text, number, or boolean. For
 * example <code>(/pow=2)</code> matches both the number 2 and the text
 * "2".</li>
 * <li>A not equal comparison matches a property that exists and is not
 * equal.</li>
 * <li>The less than and greater than comparisons compare numbers with a filter
 * value that is a number, and otherwise compare numbers and text as text.</li>
 * <li>The substring comparisons match text only.</li>
 * <li>The approximate comparison matches a regular expression anywhere in the
 * property value.</li>
 * <li>A list matches if any of its elements match.</li>
 * </ul>
 *
 * <p>
 * Originally ported from the JavaScript <code>objectPathMatcher</code> class.
 * </p>
 *
 * @author matt
 * @version 1.2
 * @since 1.67
 */
public class MapPathMatcher {

	private final @Nullable Map<String, ?> root;

	/**
	 * Constructor.
	 *
	 * @param map
	 *        the map root
	 */
	public MapPathMatcher(@Nullable Map<String, ?> map) {
		super();
		this.root = map;
	}

	/**
	 * Test if a filter matches a map.
	 *
	 * @param map
	 *        the map
	 * @param filterText
	 *        the filter in text form
	 * @return {@literal true} if the filter matches
	 * @see SearchFilter#forLDAPSearchFilterString(String)
	 */
	public static boolean matches(@Nullable Map<String, ?> map, String filterText) {
		return new MapPathMatcher(map).matches(filterText);
	}

	/**
	 * Test if a filter matches the configured map.
	 *
	 * @param map
	 *        the map
	 * @param filter
	 *        the filter to test for matches
	 *
	 * @return {@literal true} if the filter matches
	 */
	public static boolean matches(@Nullable Map<String, ?> map, SearchFilter filter) {
		return new MapPathMatcher(map).matches(filter);
	}

	/**
	 * Test if a filter matches the configured map.
	 *
	 * @param filterText
	 *        the filter in text form
	 *
	 * @return {@literal true} if the filter matches
	 * @see SearchFilter#forLDAPSearchFilterString(String)
	 */
	public boolean matches(String filterText) {
		if ( root == null ) {
			return false;
		}
		return matches(SearchFilter.forLDAPSearchFilterString(filterText));
	}

	/**
	 * Test if a filter matches the configured map.
	 *
	 * @param filter
	 *        the filter to test for matches
	 *
	 * @return {@literal true} if the filter matches
	 */
	public boolean matches(@Nullable SearchFilter filter) {
		if ( root == null || filter == null ) {
			return false;
		}
		final Boolean result = evaluate(root, filter);
		return (result != null && result);
	}

	private static interface EvalCallback {

		boolean isMatch(List<String> currPath, @Nullable Object value);
	}

	private static boolean handleCallbackValue(@Nullable Object value, List<String> currPath,
			EvalCallback callback) {
		if ( value != null && value.getClass().isArray() ) {
			Object[] valueArray = (Object[]) value;
			for ( int j = 0, len = valueArray.length; j < len; j += 1 ) {
				if ( !callback.isMatch(currPath, valueArray[j]) ) {
					return false;
				}
			}
		} else if ( value instanceof Iterable<?> ) {
			Iterable<?> valueCollection = (Iterable<?>) value;
			for ( Object colValue : valueCollection ) {
				if ( !callback.isMatch(currPath, colValue) ) {
					return false;
				}
			}
		} else if ( !callback.isMatch(currPath, value) ) {
			return false;
		}
		return true;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static boolean walkObjectPathValues(Map<String, ?> obj, List<String> pathTokens,
			EvalCallback callback) {
		String pathToken = null;
		List<String> currPath = new ArrayList<>();
		String prop = null;
		Object val = null;
		int currPathIdx = -1;

		for ( int i = 0, end = pathTokens.size() - 1; i <= end; i += 1 ) {
			pathToken = pathTokens.get(i);
			if ( pathToken.length() < 1 ) {
				continue;
			}
			currPath.add(pathToken);
			if ( "*".equals(pathToken) && i == end ) {
				currPathIdx = currPath.size() - 1;
				for ( Map.Entry<String, ?> me : obj.entrySet() ) {
					currPath.set(currPathIdx, me.getKey());
					val = me.getValue();
					if ( !handleCallbackValue(val, currPath, callback) ) {
						return false;
					}
				}
			} else if ( "**".equals(pathToken) && i < end ) {
				currPathIdx = currPath.size() - 1;
				for ( Map.Entry<String, ?> me : obj.entrySet() ) {
					currPath.set(currPathIdx, me.getKey());
					prop = me.getKey();
					val = me.getValue();

					// check if prop after ** exists
					if ( prop.equals(pathTokens.get(i + 1))
							&& ((!(val instanceof Map<?, ?>) && i + 1 == end)
									|| ((val instanceof Map<?, ?>) && i + 1 < end)) ) {
						if ( !(val instanceof Map<?, ?>) && i + 1 == end ) {
							// looking for **/X and found X
							if ( !handleCallbackValue(val, currPath, callback) ) {
								return false;
							}
						} else {
							// looking for **/X/Y and found X; start search with new path after **/X
							if ( !walkObjectPathValues((Map) val,
									pathTokens.subList(i + 2, pathTokens.size()), new EvalCallback() {

										@Override
										public boolean isMatch(List<String> nestedPath,
												@Nullable Object nestedVal) {
											List<String> p = new ArrayList<>(currPath);
											p.addAll(nestedPath);
											return callback.isMatch(p, nestedVal);
										}
									}) ) {
								return false;
							}
						}
					} else if ( (val instanceof Map<?, ?>) ) {
						if ( !walkObjectPathValues((Map) val, pathTokens.subList(i, pathTokens.size()),
								new EvalCallback() {

									@Override
									public boolean isMatch(List<String> nestedPath,
											@Nullable Object nestedVal) {
										List<String> p = new ArrayList<>(currPath);
										p.addAll(nestedPath);
										return callback.isMatch(p, nestedVal);
									}
								}) ) {
							return false;
						}
					} else if ( "*".equals(pathTokens.get(i + 1)) ) {
						if ( !handleCallbackValue(val, currPath, callback) ) {
							return false;
						}
					}
				}
				break;
			} else if ( i == end ) {
				if ( obj.containsKey(pathToken)
						&& !handleCallbackValue(obj.get(pathToken), currPath, callback) ) {
					return false;
				}
			} else if ( obj.get(pathToken) instanceof Map<?, ?> ) {
				obj = (Map) obj.get(pathToken);
			} else {
				// prop pathToken not found on obj
				break;
			}
		}
		return true;
	}

	/**
	 * Evaluate a filter.
	 *
	 * @param obj
	 *        the map to evaluate the filter on
	 * @param filter
	 *        the filter
	 * @return the result, or {@code null} if the filter does not have any
	 *         conditions
	 */
	private static @Nullable Boolean evaluate(Map<String, ?> obj, SearchFilter filter) {
		final Map<String, ?> conditions = filter.getFilter();
		if ( conditions == null ) {
			return null;
		}
		final LogicOperator op = filter.getLogicOperator();
		Boolean result = null;
		for ( Map.Entry<String, ?> me : conditions.entrySet() ) {
			final Boolean match = (me.getValue() instanceof SearchFilter child ? evaluate(obj, child)
					: Boolean.valueOf(evaluateComparison(obj, me.getKey(), filter.getCompareOperator(),
							me.getValue())));
			if ( match == null ) {
				continue;
			}
			result = match;
			if ( match.booleanValue() == (op == LogicOperator.OR) ) {
				// one match is enough for OR, and one mismatch for AND and NOT
				break;
			}
		}
		return (result != null && op == LogicOperator.NOT ? Boolean.valueOf(!result) : result);
	}

	private static boolean evaluateComparison(Map<String, ?> obj, String path, CompareOperator op,
			@Nullable Object filterValue) {
		// in case of wildcard path, only keep looking for more path matches if we haven't found a value match
		return !walkObjectPathValues(obj, Arrays.asList(path.split("/")),
				(currPath, value) -> !isMatch(value, op, filterValue));
	}

	private static boolean isMatch(@Nullable Object value, CompareOperator op,
			@Nullable Object filterValue) {
		if ( op == CompareOperator.PRESENT ) {
			return (value != null);
		} else if ( filterValue == null ) {
			return false;
		} else if ( op == CompareOperator.NOT_EQUAL ) {
			return !isEqual(value, filterValue);
		} else if ( value == null ) {
			return false;
		}
		return switch (op) {
			case EQUAL -> isEqual(value, filterValue);
			case APPROX -> Pattern.compile(filterValue.toString()).matcher(value.toString()).find();
			case SUBSTRING -> (value instanceof String s && s.contains(filterValue.toString()));
			case SUBSTRING_AT_START -> (value instanceof String s
					&& s.startsWith(filterValue.toString()));
			case LESS_THAN, LESS_THAN_EQUAL, GREATER_THAN, GREATER_THAN_EQUAL -> isOrdered(value, op,
					filterValue);
			default -> false;
		};
	}

	private static boolean isEqual(@Nullable Object value, Object filterValue) {
		if ( value == null ) {
			return false;
		} else if ( value.equals(filterValue) ) {
			return true;
		} else if ( value instanceof Number n ) {
			final Integer c = compareNumber(n, filterValue);
			return (c != null && c == 0);
		}
		return ((value instanceof String || value instanceof Boolean)
				&& value.toString().equals(filterValue.toString()));
	}

	private static boolean isOrdered(Object value, CompareOperator op, Object filterValue) {
		Integer c = null;
		if ( value instanceof Number n ) {
			c = compareNumber(n, filterValue);
		} else if ( !(value instanceof String) ) {
			return false;
		}
		if ( c == null ) {
			// compare as simple strings
			c = value.toString().compareTo(filterValue.toString());
		}
		return switch (op) {
			case LESS_THAN -> c < 0;
			case LESS_THAN_EQUAL -> c <= 0;
			case GREATER_THAN -> c > 0;
			case GREATER_THAN_EQUAL -> c >= 0;
			default -> false;
		};
	}

	/**
	 * Compare a number with a filter value.
	 *
	 * @return the comparison result, or {@code null} if either value cannot be
	 *         represented as a decimal number
	 */
	private static @Nullable Integer compareNumber(Number value, Object filterValue) {
		try {
			return new BigDecimal(value.toString()).compareTo(new BigDecimal(filterValue.toString()));
		} catch ( NumberFormatException e ) {
			return null;
		}
	}

}
