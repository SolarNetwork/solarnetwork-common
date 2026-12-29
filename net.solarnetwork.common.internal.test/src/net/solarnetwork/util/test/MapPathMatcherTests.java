/* ==================================================================
 * MapPathMatcherTests.java - 27/11/2020 10:44:14 am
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

package net.solarnetwork.util.test;

import static net.solarnetwork.util.MapPathMatcher.matches;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import org.junit.Test;
import org.springframework.util.FileCopyUtils;
import net.solarnetwork.codec.JsonUtils;
import net.solarnetwork.util.MapPathMatcher;
import net.solarnetwork.util.SearchFilter;
import net.solarnetwork.util.SearchFilter.CompareOperator;
import net.solarnetwork.util.SearchFilter.LogicOperator;

/**
 * Test cases for the {@link MapPathMatcher} class.
 * 
 * @author matt
 * @version 1.3
 */
public class MapPathMatcherTests {

	@Test
	public void noMatchEmptyObj() {
		// GIVEN
		Map<String, Object> obj = new LinkedHashMap<>();

		// THEN
		assertThat("Filter does not match", matches(obj, "(/foo=bar)"), equalTo(false));
	}

	@Test
	public void simpleMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\"}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/foo=bar)"), equalTo(true));
	}

	@Test
	public void simpleMatch_not() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\"}");

		// THEN
		assertThat("Filter matches", matches(obj, "(!(/foo=bar))"), equalTo(false));
	}

	@Test
	public void simpleNoMatchingProp() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\"}");

		// THEN
		assertThat("Filter does not match", matches(obj, "(/bar=bam)"), equalTo(false));
	}

	@Test
	public void simpleNoMatchingProp_not() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\"}");

		// THEN
		assertThat("Filter does match", matches(obj, "(!(/bar=bam))"), equalTo(true));
	}

	@Test
	public void simpleNoMatchingVal() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\"}");

		// THEN
		assertThat("Filter does not match", matches(obj, "(/foo=no)"), equalTo(false));
	}

	@Test
	public void nestedNoMatchingProp() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":{\"bim\":{\"bam\":\"baz\"}}}");

		// THEN
		assertThat("Filter does not match", matches(obj, "(/foo/bim/no=bam)"), equalTo(false));
	}

	@Test
	public void singleAndMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\"}");

		// THEN
		assertThat("Filter matches", matches(obj, "(&(/foo=bar))"), equalTo(true));
	}

	@Test
	public void multiAndMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\", \"ping\":\"pong\"}");

		// THEN
		assertThat("Filter matches", matches(obj, "(&(/foo=bar)(ping=pong)"), equalTo(true));
	}

	@Test
	public void multiAndNoMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\", \"ping\":\"pong\"}");

		// THEN
		assertThat("Filter does not match", matches(obj, "(&(/foo=NO)(ping=pong)"), equalTo(false));
		assertThat("Filter does not match", matches(obj, "(&(/foo=bar)(ping=NO)"), equalTo(false));
	}

	@Test
	public void nestedPathMultiAndMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":{\"ping\":\"pong\"}, \"bam\":\"mab\"}");

		// THEN
		assertThat("Filter matches", matches(obj, "(&(/foo/ping=pong)(/bam=mab)"), equalTo(true));
	}

	@Test
	public void nestedPathMultiAndMatch_not() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":{\"ping\":\"pong\"}, \"bam\":\"mab\"}");

		// THEN
		assertThat("Filter matches", matches(obj, "(!(&(/foo/ping=pong)(/bam=mab))"), equalTo(false));
	}

	@Test
	public void nestedPathMultiAndNoMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":{\"ping\":\"pong\"}, \"bam\":\"mab\"}");

		// THEN
		assertThat("Filter does not match", matches(obj, "(&(/foo/ping=pong)(/bam=NO)"), equalTo(false));
		assertThat("Filter does not match", matches(obj, "(&(/foo/ping=NO)(/bam=mab)"), equalTo(false));
	}

	@Test
	public void nestedPathMultiAndNoMatch_not() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":{\"ping\":\"pong\"}, \"bam\":\"mab\"}");

		// THEN
		assertThat("Filter does not match", matches(obj, "(!(&(/foo/ping=pong)(/bam=NO))"),
				equalTo(true));
		assertThat("Filter does not match", matches(obj, "(!(&(/foo/ping=NO)(/bam=mab))"),
				equalTo(true));
	}

	@Test
	public void wildPathMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils
				.getStringMap("{\"foo\":{\"a\":\"boo\", \"b\":\"bar\", \"c\":\"nah\"}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/foo/*=boo)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo/*=bar)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo/*=nah)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/foo/*=NO)"), equalTo(false));
	}

	@Test
	public void wildPathMatch_not() {
		// GIVEN
		Map<String, ?> obj = JsonUtils
				.getStringMap("{\"foo\":{\"a\":\"boo\", \"b\":\"bar\", \"c\":\"nah\"}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(!(/foo/*=boo))"), equalTo(false));
		assertThat("Filter matches", matches(obj, "(!(/foo/*=bar))"), equalTo(false));
		assertThat("Filter matches", matches(obj, "(!(/foo/*=nah))"), equalTo(false));
		assertThat("Filter does not match", matches(obj, "(!(/foo/*=NO))"), equalTo(true));
	}

	@Test
	public void wildPathMatchWithAnd() {
		// GIVEN
		Map<String, ?> obj = JsonUtils
				.getStringMap("{\"foo\":{\"a\":\"boo\", \"b\":\"bar\", \"c\":\"nah\"}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(&(/foo/*=boo)(/foo/*=bar)(/foo/*=nah))"),
				equalTo(true));
		assertThat("Filter does not match", matches(obj, "(&(/foo/*=boo)(/foo/*=bar)(/foo/*=NO))"),
				equalTo(false));
	}

	@Test
	public void wildPathMatchWithOr() {
		// GIVEN
		Map<String, ?> obj = JsonUtils
				.getStringMap("{\"foo\":{\"a\":\"boo\", \"b\":\"bar\", \"c\":\"nah\"}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(|(/foo/*=NO)(/foo/*=bar)(/foo/*=NOPE))"),
				equalTo(true));
		assertThat("Filter does not match", matches(obj, "(|(/foo/*=NO)(/foo/*=NADDA)(/foo/*=NOPE))"),
				equalTo(false));
	}

	@Test
	public void anyPathWildMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap(
				"{\"foo\":{\"a\":{\"foo\":\"boo\"}, \"b\":{\"foo\":\"bar\"}, \"c\":{\"foo\":\"nah\"}}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/**/foo=boo)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/**/foo=bar)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/**/foo=nah)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/**/foo=NO)"), equalTo(false));
	}

	@Test
	public void anyPathWildMatch_not() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap(
				"{\"foo\":{\"a\":{\"foo\":\"boo\"}, \"b\":{\"foo\":\"bar\"}, \"c\":{\"foo\":\"nah\"}}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(!(/**/foo=boo))"), equalTo(false));
		assertThat("Filter matches", matches(obj, "(!(/**/foo=bar))"), equalTo(false));
		assertThat("Filter matches", matches(obj, "(!(/**/foo=nah))"), equalTo(false));
		assertThat("Filter does not match", matches(obj, "(!(/**/foo=NO))"), equalTo(true));
	}

	@Test
	public void anyPathWildAndWildMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap(
				"{\"foo\":{\"a\":{\"foo\":\"boo\"}, \"b\":{\"foo\":\"bar\"}, \"c\":{\"foo\":\"nah\"}}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/**/*=boo)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/**/*=bar)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/**/*=nah)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/**/*=NO)"), equalTo(false));
	}

	@Test
	public void anyPathWildSubpath() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap(
				"{\"foo\":{\"a\":{\"foo\":\"boo\"}, \"b\":{\"foo\":\"bar\"}, \"c\":{\"foo\":\"nah\"}}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/foo/**/*=boo)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo/**/*=bar)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo/**/*=nah)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/foo/**/*=NO)"), equalTo(false));
	}

	private Map<String, Object> jsonResource(String name) {
		try (InputStream in = getClass().getResourceAsStream(name)) {
			String json = FileCopyUtils
					.copyToString(new InputStreamReader(in, Charset.forName("UTF-8")));
			return JsonUtils.getStringMap(json);
		} catch ( IOException e ) {
			throw new RuntimeException("Error loading JSON resource [" + name + "]: " + e.toString());
		}
	}

	@Test
	public void anyPathWildSubpathLarge() {
		// GIVEN
		Map<String, ?> obj = jsonResource("meta-01.json");

		// THEN
		assertThat("Filter matches",
				matches(obj, "(/pm/esi-resource/**/characteristics/responseTime/maxMillis<70000)"),
				equalTo(true));
	}

	@Test
	public void andWithNestedOr() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap(
				"{\"boo\":\"ya\", \"foo\":{\"a\":{\"foo\":\"boo\", \"bim\":\"bam\"}, \"b\":{\"foo\":\"bar\"}, \"c\":{\"foo\":\"nah\"}}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(&(|(/foo/a/bim=bam)(/boo=NO))(/foo/c/foo=nah))"),
				equalTo(true));
		assertThat("Filter matches", matches(obj, "(&(|(/foo/a/bim=NO)(/boo=ya))(/foo/c/foo=nah))"),
				equalTo(true));
		assertThat("Filter does not match",
				matches(obj, "(&(|(/foo/a/bim=NO)(/boo=NOPE))(/foo/c/foo=nah))"), equalTo(false));
		assertThat("Filter does not match",
				matches(obj, "(&(|(/foo/a/bim=bam)(/boo=NO))(/foo/c/foo=NO))"), equalTo(false));
	}

	@Test
	public void andWithNestedOr_not() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap(
				"{\"boo\":\"ya\", \"foo\":{\"a\":{\"foo\":\"boo\", \"bim\":\"bam\"}, \"b\":{\"foo\":\"bar\"}, \"c\":{\"foo\":\"nah\"}}}");

		// THEN
		assertThat("Filter does not match",
				matches(obj, "(&(!(|(/foo/a/bim=bam)(/boo=NO)))(/foo/c/foo=nah))"), equalTo(false));
		assertThat("Filter does not match",
				matches(obj, "(&(!(|(/foo/a/bim=NO)(/boo=ya)))(/foo/c/foo=nah))"), equalTo(false));
		assertThat("Filter does match",
				matches(obj, "(&(!(|(/foo/a/bim=NO)(/boo=NOPE)))(/foo/c/foo=nah))"), equalTo(true));
		assertThat("Filter does not match",
				matches(obj, "(&(|(/foo/a/bim=bam)(/boo=NO))(!(/foo/c/foo=NO)))"), equalTo(true));
	}

	@Test
	public void andWithNestedOrNestedAnd() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap(
				"{\"boo\":\"ya\", \"foo\":{\"a\":{\"foo\":\"boo\", \"bim\":\"bam\"}, \"b\":{\"foo\":\"bar\"}, \"c\":{\"foo\":\"nah\"}}}");

		// THEN
		assertThat("Filter matches",
				matches(obj, "(&(|(/foo/a/bim=NO)(&(/boo=ya)(/foo/a/foo=boo)))(/foo/c/foo=nah))"),
				equalTo(true));
		assertThat("Filter does not match",
				matches(obj, "(&(|(/foo/a/bim=NO)(&(/boo=ya)(/foo/a/foo=NO)))(/foo/c/foo=nah))"),
				equalTo(false));
		assertThat("Filter does not match",
				matches(obj, "(&(|(/foo/a/bim=NO)(&(/boo=ya)(/foo/a/foo=boo)))(/foo/c/foo=NO))"),
				equalTo(false));
	}

	@Test
	public void arrayMatchSingle() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":[\"one\",\"two\",\"three\"]}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/foo=one)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo=two)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo=three)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/foo=NO)"), equalTo(false));
	}

	@Test
	public void arrayMatchNested() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":{\"bar\":[\"one\",\"two\",\"three\"]}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/foo/bar=one)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo/bar=two)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo/bar=three)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/foo/bar=NO)"), equalTo(false));
	}

	@Test
	public void arrayTryWalk() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":[\"one\",\"two\",\"three\"]}");

		// THEN
		assertThat("Filter does not match", matches(obj, "(/foo/bar=one)"), equalTo(false));
	}

	@Test
	public void arrayMatchAnd() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":[\"one\",\"two\",\"three\"]}");

		// THEN
		assertThat("Filter matches", matches(obj, "(&(/foo=one)(/foo=two))"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(&(/foo=one)(/foo=two)(/foo=three))"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(&(/foo=one)(/foo=NO)(/foo=three))"),
				equalTo(false));
	}

	@Test
	public void arrayMatchOr() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":[\"one\",\"two\",\"three\"]}");

		// THEN
		assertThat("Filter matches", matches(obj, "(|(/foo=A)(/foo=two))"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(|(/foo=A)(/foo=two)(/foo=three))"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(|(/foo=A)(/foo=B)(/foo=C))"), equalTo(false));
	}

	@Test
	public void arrayMatchNot() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":[\"one\",\"two\",\"three\"]}");

		// THEN
		assertThat("Filter matches", matches(obj, "(!(/foo=A))"), equalTo(true));
		assertThat("Filter does not matche", matches(obj, "(!(/foo=one))"), equalTo(false));
	}

	@Test
	public void regexMatch() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\"}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/foo~=ba.*)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/foo~=ba.*m)"), equalTo(false));
	}

	@Test
	public void regexMatchArray() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":[\"bar\",\"bam\",\"pow\"]}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/foo~=ba.*)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo~=^p.*w$)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/foo~=d.*)"), equalTo(false));
	}

	@Test
	public void regexMatchObject() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":{\"bar\":\"bam\"}}");

		// THEN
		assertThat("Filter matches", matches(obj, "(/foo~=.*)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo~=.*bar.*)"), equalTo(true));
		assertThat("Filter matches", matches(obj, "(/foo~=.*bam.*)"), equalTo(true));
		assertThat("Filter does not match", matches(obj, "(/foo~=.*pow.*)"), equalTo(false));
	}

	private static void assertMatches(Map<String, ?> obj, String... filters) {
		for ( String filter : filters ) {
			assertThat("Filter matches: " + filter, matches(obj, filter), equalTo(true));
		}
	}

	private static void assertNoMatch(Map<String, ?> obj, String... filters) {
		for ( String filter : filters ) {
			assertThat("Filter does not match: " + filter, matches(obj, filter), equalTo(false));
		}
	}

	@Test
	public void regexMatch_part() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"foo\":\"bar\"}");

		// THEN
		assertMatches(obj, "(/foo~=a)", "(/foo~=^b)", "(/foo~=r$)", "(/foo~=^bar$)");
		assertNoMatch(obj, "(/foo~=^a)", "(/foo~=a$)", "(/foo~=^$)");
	}

	@Test
	public void equal_number() {
		// GIVEN
		Map<String, ?> obj = JsonUtils
				.getStringMap("{\"i\":1, \"d\":1.5, \"n\":-2, \"t\":\"1\", \"l\":[3,4]}");

		// THEN
		assertMatches(obj, "(/i=1)", "(/i=1.0)", "(/d=1.5)", "(/d=1.50)", "(/n=-2)", "(/t=1)", "(/l=4)");
		assertNoMatch(obj, "(/i=2)", "(/i=x)", "(/i=true)", "(/d=1)", "(/n=2)", "(/t=1.0)", "(/l=5)");
	}

	@Test
	public void equal_boolean() {
		// GIVEN
		Map<String, ?> obj = JsonUtils
				.getStringMap("{\"t\":true, \"f\":false, \"s\":\"true\", \"n\":1, \"l\":[false,true]}");

		// THEN
		assertMatches(obj, "(/t=true)", "(/f=false)", "(/s=true)", "(/l=true)", "(/l=false)");
		assertNoMatch(obj, "(/t=false)", "(/f=true)", "(/s=false)", "(/n=true)", "(/t=True)", "(/t=1)");
	}

	@Test
	public void equal_objectValues() {
		// GIVEN
		Map<String, ?> obj = Map.of("n", 1L, "b", true, "t", "true", "nan", Double.NaN);

		// THEN
		for ( SearchFilter f : new SearchFilter[] { new SearchFilter("n", 1, CompareOperator.EQUAL),
				new SearchFilter("b", Boolean.TRUE, CompareOperator.EQUAL),
				new SearchFilter("t", Boolean.TRUE, CompareOperator.EQUAL),
				new SearchFilter("nan", Double.NaN, CompareOperator.EQUAL),
				new SearchFilter("nan", 1, CompareOperator.NOT_EQUAL) } ) {
			assertThat("Filter matches: " + f, matches(obj, f), equalTo(true));
		}
		for ( SearchFilter f : new SearchFilter[] { new SearchFilter("n", 2, CompareOperator.EQUAL),
				new SearchFilter("b", Boolean.FALSE, CompareOperator.EQUAL),
				new SearchFilter("nan", 1, CompareOperator.EQUAL),
				new SearchFilter("n", null, CompareOperator.EQUAL),
				new SearchFilter("n", null, CompareOperator.NOT_EQUAL),
				new SearchFilter("n", null, CompareOperator.APPROX) } ) {
			assertThat("Filter does not match: " + f, matches(obj, f), equalTo(false));
		}
	}

	@Test
	public void notEqual() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap(
				"{\"t\":\"x\", \"n\":1, \"b\":true, \"z\":null, \"m\":{\"a\":\"x\"}, \"l\":[\"x\",\"y\"], \"s\":[\"x\"], \"e\":[]}");

		// THEN
		assertMatches(obj, "(/t<>y)", "(/t!=y)", "(/t<>1)", "(/n<>2)", "(/n<>x)", "(/b<>false)",
				"(/b<>x)", "(/z<>x)", "(/m<>x)", "(/m/a<>y)", "(/l<>x)", "(/*<>x)", "(/**/a<>y)",
				"(!(/t<>x))", "(!(/missing<>x))");
		assertNoMatch(obj, "(/t<>x)", "(/n<>1)", "(/n<>1.0)", "(/b<>true)", "(/m/a<>x)", "(/s<>x)",
				"(/e<>x)", "(/missing<>x)", "(/m/missing<>x)", "(/**/missing<>x)", "(!(/t<>y))");
	}

	@Test
	public void notEqual_anyPathNull() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"m\":{\"a\":null}}");

		// THEN
		assertMatches(obj, "(/m/a<>x)", "(/**/a<>x)", "(/m/*<>x)", "(/**/*<>x)");
		assertNoMatch(obj, "(/m/a=*)", "(/**/a=*)", "(/**/a=x)");
	}

	@Test
	public void substring() {
		// GIVEN
		Map<String, ?> obj = JsonUtils
				.getStringMap("{\"t\":\"food\", \"n\":123, \"b\":true, \"l\":[\"bar\",\"food\"]}");

		// THEN
		assertMatches(obj, "(/t=foo*)", "(/t=food*)", "(/t=*oo*)", "(/t=*food*)", "(/l=fo*)", "(/l=*a*)",
				"(!(/t=oo*))");
		assertNoMatch(obj, "(/t=oo*)", "(/t=*x*)", "(/t=*f.o*)", "(/t=f.*)", "(/n=12*)", "(/n=*2*)",
				"(/b=t*)", "(/missing=foo*)", "(/missing=*foo*)");
	}

	@Test
	public void compare_text() {
		// GIVEN
		Map<String, ?> obj = JsonUtils
				.getStringMap("{\"t\":\"b\", \"d\":\"2026-02-01\", \"l\":[\"a\",\"c\"]}");

		// THEN
		assertMatches(obj, "(/t>a)", "(/t>=b)", "(/t<c)", "(/t<=b)", "(/d>2026-01-31)", "(/l>b)",
				"(/l<b)");
		assertNoMatch(obj, "(/t>b)", "(/t>=c)", "(/t<b)", "(/t<=a)", "(/d<2026-01-31)", "(/l>c)",
				"(/missing>a)");
	}

	@Test
	public void compare_number() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"n\":5, \"d\":10.5}");

		// THEN
		assertMatches(obj, "(/n>4)", "(/n<10)", "(/n>=5)", "(/n<=5.0)", "(/d>9)", "(/d<=10.50)");
		assertNoMatch(obj, "(/n>5)", "(/n>10)", "(/n<5)", "(/d<9)");
	}

	@Test
	public void compare_otherTypes() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"b\":true, \"m\":{\"a\":1}, \"z\":null}");

		// THEN
		assertNoMatch(obj, "(/b>a)", "(/b<z)", "(/b>=true)", "(/m>1)", "(/m<=x)", "(/z>1)", "(/z<1)");
	}

	@Test
	public void nestedNot() {
		// THEN
		assertLogic("(!(|(a=1)(!(b=1))))", v -> !(v[0] || !v[1]));
		assertLogic("(!(&(a=1)(!(b=1))))", v -> !(v[0] && !v[1]));
		assertLogic("(!(!(a=1)))", v -> v[0]);
		assertLogic("(!(!(!(a=1))))", v -> !v[0]);
		assertLogic("(!(|(!(a=1))(!(b=1))(!(c=1))))", v -> v[0] && v[1] && v[2]);
		assertLogic("(!(|(!(a=1))(&(b=1)(!(c=1)))))", v -> !(!v[0] || (v[1] && !v[2])));
		assertLogic("(&(!(|(a=1)(!(b=1))))(c=1))", v -> !(v[0] || !v[1]) && v[2]);
		assertLogic("(|(!(&(a=1)(!(b=1))))(c=1))", v -> !(v[0] && !v[1]) || v[2]);
		assertLogic("(&(|(a=1)(!(b=1)))(!(&(b=1)(!(c=1)))))", v -> (v[0] || !v[1]) && !(v[1] && !v[2]));
	}

	@Test
	public void nestedAndOr() {
		// THEN
		assertLogic("(|(&(a=1)(b=1))(&(b=1)(c=1)))", v -> (v[0] && v[1]) || (v[1] && v[2]));
		assertLogic("(&(|(a=1)(b=1))(|(b=1)(c=1)))", v -> (v[0] || v[1]) && (v[1] || v[2]));
		assertLogic("(|(a=1)(&(b=1)(|(a=1)(c=1))))", v -> v[0] || (v[1] && (v[0] || v[2])));
	}

	@Test
	public void not_multi() {
		// THEN
		assertLogic("(!(a=1)(b=1))", v -> !(v[0] && v[1]));
	}

	/**
	 * Verify a filter on the properties {@code a}, {@code b}, and {@code c},
	 * with all combinations of matching and not matching.
	 */
	private static void assertLogic(String filter, Predicate<boolean[]> expected) {
		for ( int i = 0; i < 8; i++ ) {
			boolean[] v = new boolean[] { (i & 1) != 0, (i & 2) != 0, (i & 4) != 0 };
			Map<String, ?> obj = Map.of("a", v[0] ? "1" : "0", "b", v[1] ? "1" : "0", "c",
					v[2] ? "1" : "0");
			assertThat("Filter " + filter + " on " + new TreeMap<>(obj), matches(obj, filter),
					equalTo(expected.test(v)));
		}
	}

	@Test
	public void multipleComparisons() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"a\":\"x\", \"b\":\"y\"}");
		Map<String, String> one = new LinkedHashMap<>();
		one.put("a", "no");
		one.put("b", "y");

		// THEN
		assertThat("OR matches", matches(obj, new SearchFilter(one, LogicOperator.OR)), equalTo(true));
		assertThat("AND does not match", matches(obj, new SearchFilter(one, LogicOperator.AND)),
				equalTo(false));
		assertThat("NOT matches", matches(obj, new SearchFilter(one, LogicOperator.NOT)), equalTo(true));
	}

	@Test
	public void serviceProperties() {
		// GIVEN
		Map<String, ?> obj = Map.of("objectClass", new String[] { "a.b.C", "a.b.D" }, "service.id", 12L,
				"role", new String[] { "datum-filter", "global" });

		// THEN
		assertMatches(obj, "(objectClass?*)", "(objectClass=a.b.D)", "(service.id=12)",
				"(&(role=datum-filter)(role=global))", "(!(role=user))");
		assertNoMatch(obj, "(!(role=datum-filter))", "(&(role=datum-filter)(role=user))",
				"(service.id=1)", "(missing?*)");
	}

	@Test
	public void noConditions() {
		// GIVEN
		Map<String, ?> obj = JsonUtils.getStringMap("{\"a\":\"x\"}");

		// THEN
		assertNoMatch(obj, "(&)", "(|)", "(!)", "(&(|))", "");
	}

}
