/* ==================================================================
 * ArrayUtilsTests.java - 16/03/2018 7:04:22 AM
 *
 * Copyright 2018 SolarNetwork.net Dev Team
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

package net.solarnetwork.util.test;

import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenExceptionOfType;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayContaining;
import static org.hamcrest.Matchers.arrayWithSize;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.sameInstance;
import java.lang.reflect.InvocationTargetException;
import org.junit.Test;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectFactory;
import net.solarnetwork.util.ArrayUtils;

/**
 * Test cases for the {@link ArrayUtils} class.
 *
 * @author matt
 * @version 1.4
 */
public class ArrayUtilsTests {

	public static class FooBean {

		private final int index;

		public FooBean() {
			this(-1);
		}

		public FooBean(int index) {
			super();
			this.index = index;
		}
	}

	public static class ThrowingBean {

		public ThrowingBean() {
			throw new IllegalStateException("Not today.");
		}
	}

	private static class FooBeanFactory implements ObjectFactory<FooBean> {

		private int count;

		private FooBeanFactory(int start) {
			super();
			this.count = start;
		}

		@Override
		public FooBean getObject() throws BeansException {
			return new FooBean(count++);
		}

	}

	@Test
	public void adjustArrayLengthNullInput() {
		FooBean[] result = ArrayUtils.arrayWithLength(null, 0, FooBean.class, null);
		assertThat("Empty array created", result, arrayWithSize(0));
	}

	@Test
	public void adjustArrayLengthNullInputNegativeCount() {
		FooBean[] result = ArrayUtils.arrayWithLength(null, -5, FooBean.class, null);
		assertThat("Empty array created", result, arrayWithSize(0));
	}

	@Test
	public void adjustArrayLengthNoAdjustment() {
		FooBean[] array = new FooBean[5];
		FooBean[] result = ArrayUtils.arrayWithLength(array, 5, FooBean.class, null);
		assertThat("Source array returned", result, sameInstance(array));
	}

	@Test
	public void adjustArrayLengthShorter_ignored() {
		FooBean[] array = new FooBean[] { new FooBean(0), new FooBean(1) };
		FooBean[] result = ArrayUtils.arrayOfLength(array, 1, FooBean.class, false, null);
		assertThat("Input array returned", result, sameInstance(array));
	}

	@Test
	public void adjustArrayLengthShorter() {
		FooBean[] array = new FooBean[] { new FooBean(0), new FooBean(1) };
		FooBean[] result = ArrayUtils.arrayOfLength(array, 1, FooBean.class, true, null);
		assertThat("New array returned", result, not(sameInstance(array)));
		assertThat("New array length", result, arrayWithSize(1));
		assertThat("Item 0 copied", result[0], sameInstance(array[0]));
	}

	@Test
	public void adjustArrayLengthToZero() {
		FooBean[] array = new FooBean[] { new FooBean(0), new FooBean(1) };
		FooBean[] result = ArrayUtils.arrayOfLength(array, 0, FooBean.class, true, null);
		assertThat("New array returned", result, not(sameInstance(array)));
		assertThat("New array length", result, arrayWithSize(0));
	}

	@Test
	public void adjustArrayLengthNullInputLonger() {
		FooBean[] result = ArrayUtils.arrayWithLength(null, 3, FooBean.class, null);
		assertThat("New array returned", result, notNullValue());
		assertThat("New array length", result, arrayWithSize(3));
		for ( int i = 0; i < 3; i += 1 ) {
			assertThat("Item.index " + i, result[i].index, equalTo(-1));
		}
	}

	@Test
	public void adjustArrayLengthLonger() {
		FooBean[] array = new FooBean[] { new FooBean(0) };
		FooBean[] result = ArrayUtils.arrayWithLength(array, 3, FooBean.class, null);
		assertThat("New array returned", result, not(sameInstance(array)));
		assertThat("New array length", result, arrayWithSize(3));
		assertThat("Item 0 copied", result[0], sameInstance(array[0]));
		for ( int i = 1; i < 3; i += 1 ) {
			assertThat("Item.index " + i, result[i].index, equalTo(-1));
		}
	}

	@Test
	public void adjustArrayLengthLongerWithFactory() {
		FooBean[] array = new FooBean[] { new FooBean(0) };
		FooBean[] result = ArrayUtils.arrayWithLength(array, 3, FooBean.class, new FooBeanFactory(1));
		assertThat("New array returned", result, not(sameInstance(array)));
		assertThat("New array length", result, arrayWithSize(3));
		assertThat("Item 0 copied", result[0], sameInstance(array[0]));
		for ( int i = 1; i < 3; i += 1 ) {
			assertThat("Item.index " + i, result[i].index, equalTo(i));
		}
	}

	@Test
	public void adjustArrayLengthLongerWithFactoryFunction() {
		FooBean[] array = new FooBean[] { new FooBean(0) };
		FooBean[] result = ArrayUtils.arrayOfLength(array, 3, FooBean.class, FooBean::new);
		assertThat("New array returned", result, not(sameInstance(array)));
		assertThat("New array length", result, arrayWithSize(3));
		assertThat("Item 0 copied", result[0], sameInstance(array[0]));
		for ( int i = 1; i < 3; i += 1 ) {
			assertThat("Item.index " + i, result[i].index, equalTo(-1));
		}
	}

	@Test
	public void adjustArrayLengthLonger_noDefaultConstructor() {
		// @formatter:off
		thenExceptionOfType(RuntimeException.class)
			.isThrownBy(() -> ArrayUtils.arrayOfLength(new Integer[0], 1, Integer.class, null))
			.as("Missing no-argument constructor wrapped in RuntimeException")
			.withCauseInstanceOf(NoSuchMethodException.class)
			;
		// @formatter:on
	}

	@Test
	public void adjustArrayLengthLonger_constructorThrows() {
		// @formatter:off
		thenExceptionOfType(RuntimeException.class)
			.isThrownBy(() -> ArrayUtils.arrayOfLength(new ThrowingBean[0], 1, ThrowingBean.class,
					null))
			.as("Constructor exception wrapped in RuntimeException")
			.withCauseInstanceOf(InvocationTargetException.class)
			.havingCause()
			.havingCause()
			.isInstanceOf(IllegalStateException.class)
			;
		// @formatter:on
	}

	@Test
	public void filterByEnabledDisabledWithNullArgs() {
		String[] src = new String[] { "a", "b", "c" };
		String[] res = ArrayUtils.filterByEnabledDisabled(src, null, null);
		assertThat("Input returned", res, sameInstance(src));
		assertThat("Result", res, arrayContaining("a", "b", "c"));
	}

	@Test
	public void filterByEnabledDisabledWithEnabled() {
		String[] src = new String[] { "a", "b", "c" };
		String[] res = ArrayUtils.filterByEnabledDisabled(src, new String[] { "a", "c" }, null);
		assertThat("New array returned", res, not(sameInstance(src)));
		assertThat("Result", res, arrayContaining("a", "c"));
	}

	@Test
	public void filterByEnabledDisabledWithDisabled() {
		String[] src = new String[] { "a", "b", "c" };
		String[] res = ArrayUtils.filterByEnabledDisabled(src, null, new String[] { "a", "c" });
		assertThat("New array returned", res, not(sameInstance(src)));
		assertThat("Result", res, arrayContaining("b"));
	}

	@Test
	public void filterByEnabledDisabledWithEnabledAndDisabled() {
		String[] src = new String[] { "a", "b", "c" };
		String[] res = ArrayUtils.filterByEnabledDisabled(src, new String[] { "a", "b" },
				new String[] { "a" });
		assertThat("New array returned", res, not(sameInstance(src)));
		assertThat("Result", res, arrayContaining("b"));
	}

	@Test
	public void filterByEnabledDisabledWithEnabledAndDisabledNoneLeft() {
		String[] src = new String[] { "a", "b", "c" };
		String[] res = ArrayUtils.filterByEnabledDisabled(src, new String[] { "a", "b" },
				new String[] { "a", "b" });
		assertThat("New array returned", res, not(sameInstance(src)));
		assertThat("Result", res, arrayWithSize(0));
	}

	@Test
	public void filterByEnabledDisabledWithEnabledAndDisabledPatterns() {
		String[] src = new String[] { "TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA384",
				"TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384", "TLS_RSA_WITH_AES_128_CBC_SHA256",
				"TLS_RSA_WITH_AES_128_GCM_SHA256" };
		String[] res = ArrayUtils.filterByEnabledDisabled(src, new String[] { "^TLS_ECDHE" },
				new String[] { "_CBC_" });
		assertThat("New array returned", res, not(sameInstance(src)));
		assertThat("Result", res, arrayContaining("TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384"));
	}

	@Test
	public void filterByEnabledDisabledWithDisabledPatterns() {
		String[] src = new String[] { "TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA384",
				"TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384", "TLS_RSA_WITH_AES_128_CBC_SHA256",
				"TLS_RSA_WITH_AES_128_GCM_SHA256" };
		String[] res = ArrayUtils.filterByEnabledDisabled(src, null, new String[] { "_CBC_" });
		assertThat("New array returned", res, not(sameInstance(src)));
		assertThat("Result", res, arrayContaining("TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384",
				"TLS_RSA_WITH_AES_128_GCM_SHA256"));
	}

	@Test
	public void isOnlyNull_null() {
		assertThat("Null input is truthy", ArrayUtils.isOnlyNull(null), is(true));
	}

	@Test
	public void isOnlyNull_empty() {
		assertThat("Empty input is truthy", ArrayUtils.isOnlyNull(new String[0]), is(true));
	}

	@Test
	public void isOnlyNull_allNull() {
		assertThat("Array with all null elements is truthy",
				ArrayUtils.isOnlyNull(new String[] { null, null, null }), is(true));
	}

	@Test
	public void isOnlyNull_allNull_2d() {
		assertThat("2D array with all null elements is truthy",
				ArrayUtils.isOnlyNull(new String[][] { null, null, null }), is(true));
	}

	@Test
	public void isOnlyNull_notAllNull() {
		assertThat("Array with a non-null element is falsy",
				ArrayUtils.isOnlyNull(new String[] { null, "hi", null }), is(false));
	}

	@Test
	public void copyArray_null() {
		// GIVEN
		final String[] array = null;

		// THEN
		then(ArrayUtils.copyArray(array)).as("Null input returns null").isNull();
	}

	@Test
	public void copyArray_empty() {
		// GIVEN
		final String[] array = new String[0];

		// THEN
		// @formatter:off
		then(ArrayUtils.copyArray(array))
			.as("Copy returned")
			.isNotSameAs(array)
			.as("Copy is equal")
			.isEqualTo(array)
			;
		// @formatter:on
	}

	@Test
	public void copyArray() {
		// GIVEN
		final String[] array = new String[] { "a", "b", "c" };

		// THEN
		// @formatter:off
		then(ArrayUtils.copyArray(array))
			.as("Copy returned")
			.isNotSameAs(array)
			.as("Copy is equal")
			.isEqualTo(array)
			;
		// @formatter:on
	}

}
