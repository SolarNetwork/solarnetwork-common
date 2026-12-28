/* ==================================================================
 * JdbcBulkLoadingContextSupportTests.java - 4/05/2026 10:19:36 am
 *
 * Copyright 2026 SolarNetwork.net Dev Team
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

package net.solarnetwork.dao.jdbc.test;

import static net.solarnetwork.test.EasyMockUtils.assertWith;
import static org.assertj.core.api.BDDAssertions.from;
import static org.assertj.core.api.BDDAssertions.then;
import static org.assertj.core.api.BDDAssertions.thenThrownBy;
import static org.easymock.EasyMock.expect;
import static org.easymock.EasyMock.expectLastCall;
import static org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.easymock.EasyMock;
import org.jspecify.annotations.Nullable;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import net.solarnetwork.dao.BasicBulkLoadingOptions;
import net.solarnetwork.dao.BulkLoadingDao.LoadingExceptionHandler;
import net.solarnetwork.dao.BulkLoadingDao.LoadingOptions;
import net.solarnetwork.dao.BulkLoadingDao.LoadingTransactionMode;
import net.solarnetwork.dao.jdbc.JdbcBulkLoadingContextSupport;

/**
 * Test cases for the {@link JdbcBulkLoadingContextSupport} class.
 *
 * @author matt
 * @version 1.1
 */
public class JdbcBulkLoadingContextSupportTests {

	private static final String BULK_LOAD_SQL = "{call load_data(?)}";

	private PlatformTransactionManager txManager;
	private DataSource dataSource;
	private Connection jdbcConnection;
	private CallableStatement jdbcStatement;

	private static class TestContext extends JdbcBulkLoadingContextSupport<Integer> {

		private List<Integer> loaded = new ArrayList<>(8);
		private @Nullable Integer failOn;

		private TestContext(@Nullable PlatformTransactionManager txManager, DataSource dataSource,
				String sql, LoadingOptions options,
				@Nullable LoadingExceptionHandler<Integer> exceptionHandler) {
			super(txManager, dataSource, sql, options, exceptionHandler);
		}

		@Override
		protected boolean doLoad(Integer entity, PreparedStatement stmt, long index)
				throws SQLException {
			if ( entity.equals(failOn) ) {
				throw new SQLException("Failed on " + entity);
			}
			loaded.add(entity);
			return true;
		}

	}

	@Before
	public void setup() {
		txManager = EasyMock.createMock(PlatformTransactionManager.class);
		dataSource = EasyMock.createMock(DataSource.class);
		jdbcConnection = EasyMock.createMock(Connection.class);
		jdbcStatement = EasyMock.createMock(CallableStatement.class);
	}

	@After
	public void teardown() {
		EasyMock.verify(txManager, dataSource, jdbcConnection, jdbcStatement);
	}

	private void givenBatches(int count) throws SQLException {
		// start batch transactions
		final var txDef = new DefaultTransactionDefinition(PROPAGATION_REQUIRES_NEW);
		expect(txManager.getTransaction(txDef)).andAnswer(() -> new SimpleTransactionStatus())
				.times(count);

		// get the DB connections, disable auto-commit
		expect(dataSource.getConnection()).andReturn(jdbcConnection).times(count);
		jdbcConnection.setAutoCommit(false);
		expectLastCall().times(count);

		// prepare the load calls
		expect(jdbcConnection.prepareCall(BULK_LOAD_SQL)).andReturn(jdbcStatement).times(count);

		// close statements
		expect(jdbcStatement.isClosed()).andReturn(false).times(count);
		jdbcStatement.close();
		expectLastCall().times(count);

		// close batch connections
		jdbcConnection.close();
		expectLastCall().times(count);
	}

	private static TransactionStatus completed() {
		return assertWith(txStatus -> {
			if ( txStatus instanceof SimpleTransactionStatus txs ) {
				txs.setCompleted();
			}
		});
	}

	private void replayAll() {
		EasyMock.replay(txManager, dataSource, jdbcConnection, jdbcStatement);
	}

	@Test
	public void load_batch() throws Exception {
		// GIVEN
		final var opts = new BasicBulkLoadingOptions(null, 4, LoadingTransactionMode.BatchTransactions,
				null);
		final var data = List.of(1, 2, 3, 4, 5, 6);

		// start batch transaction, should be called 2x
		final var txDef = new DefaultTransactionDefinition(PROPAGATION_REQUIRES_NEW);
		expect(txManager.getTransaction(txDef)).andAnswer(() -> new SimpleTransactionStatus()).times(2);

		// get the DB connection, disable auto-commit
		expect(dataSource.getConnection()).andReturn(jdbcConnection).times(2);
		jdbcConnection.setAutoCommit(false);
		expectLastCall().times(2);

		// prepare the load call
		expect(jdbcConnection.prepareCall(BULK_LOAD_SQL)).andReturn(jdbcStatement).times(2);

		// commit batch transactions
		txManager.commit(assertWith(txStatus -> {
			if ( txStatus instanceof SimpleTransactionStatus txs ) {
				txs.setCompleted();
			}
		}));
		expectLastCall().times(2);

		// close statements
		expect(jdbcStatement.isClosed()).andReturn(false).times(2);
		jdbcStatement.close();
		expectLastCall().times(2);

		// close batch connections
		jdbcConnection.close();
		expectLastCall().times(2);

		// WHEN
		replayAll();
		try (TestContext ctx = new TestContext(txManager, dataSource, BULK_LOAD_SQL, opts, null)) {
			for ( Integer d : data ) {
				ctx.load(d);
			}
			ctx.commit();

			// THEN
			// @formatter:off
			then(ctx)
				.as("Context tracked loaded count equal to given datum")
				.returns((long)data.size(), from(TestContext::getLoadedCount))
				.as("Context tracked comitted count equal to given datum")
				.returns((long)data.size(), from(TestContext::getCommittedCount))
				.as("Loaded given datum")
				.returns(data, from(c -> c.loaded))
				;
			// @formatter:on
		}
	}

	@Test
	public void load_batch_countsWhileLoading() throws Exception {
		// GIVEN
		final var opts = new BasicBulkLoadingOptions(null, 4, LoadingTransactionMode.BatchTransactions,
				null);
		final var data = List.of(1, 2, 3, 4, 5, 6);

		givenBatches(2);

		// commit both batch transactions
		txManager.commit(completed());
		expectLastCall().times(2);

		// WHEN
		replayAll();
		final List<Long> loadedCounts = new ArrayList<>(8);
		final List<Long> committedCounts = new ArrayList<>(8);
		try (TestContext ctx = new TestContext(txManager, dataSource, BULK_LOAD_SQL, opts, null)) {
			for ( Integer d : data ) {
				ctx.load(d);
				loadedCounts.add(ctx.getLoadedCount());
				committedCounts.add(ctx.getCommittedCount());
			}
			ctx.commit();
			loadedCounts.add(ctx.getLoadedCount());
			committedCounts.add(ctx.getCommittedCount());
		}

		// THEN
		// @formatter:off
		then(loadedCounts)
			.as("Loaded count increments with each entity")
			.containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 6L)
			;
		then(committedCounts)
			.as("Committed count increments only after each batch is committed")
			.containsExactly(0L, 0L, 0L, 0L, 4L, 4L, 6L)
			;
		// @formatter:on
	}

	@Test
	public void load_batch_failure() throws Exception {
		// GIVEN
		final var opts = new BasicBulkLoadingOptions(null, 2, LoadingTransactionMode.BatchTransactions,
				null);

		givenBatches(3);

		// commit first two batch transactions, roll back the third
		txManager.commit(completed());
		expectLastCall().times(2);
		txManager.rollback(completed());

		// WHEN
		replayAll();
		final var ctx = new TestContext(txManager, dataSource, BULK_LOAD_SQL, opts, (t, context) -> {
			throw new IllegalStateException(t);
		});
		try (ctx) {
			ctx.failOn = 6;
			for ( Integer d : List.of(1, 2, 3, 4, 5) ) {
				ctx.load(d);
			}
			thenThrownBy(() -> ctx.load(6)).as("Failure passed to exception handler")
					.isInstanceOf(IllegalStateException.class);
		}

		// THEN
		// @formatter:off
		then(ctx)
			.as("Loaded count includes the entity of the failed batch")
			.returns(5L, from(TestContext::getLoadedCount))
			.as("Committed count does not include the entity of the failed batch")
			.returns(4L, from(TestContext::getCommittedCount))
			;
		// @formatter:on
	}

	@Test
	public void load_batch_rollback() throws Exception {
		// GIVEN
		final var opts = new BasicBulkLoadingOptions(null, 4, LoadingTransactionMode.BatchTransactions,
				null);

		givenBatches(2);

		// commit first batch transaction, roll back the second
		txManager.commit(completed());
		txManager.rollback(completed());

		// WHEN
		replayAll();
		final var ctx = new TestContext(txManager, dataSource, BULK_LOAD_SQL, opts, null);
		try (ctx) {
			for ( Integer d : List.of(1, 2, 3, 4, 5, 6) ) {
				ctx.load(d);
			}
			ctx.rollback();
		}

		// THEN
		// @formatter:off
		then(ctx)
			.as("Loaded count reset to the committed batch")
			.returns(4L, from(TestContext::getLoadedCount))
			.as("Committed count is that of the committed batch")
			.returns(4L, from(TestContext::getCommittedCount))
			;
		// @formatter:on
	}

	@Test
	public void load_singleTransaction() throws Exception {
		// GIVEN
		final var opts = new BasicBulkLoadingOptions(null, null,
				LoadingTransactionMode.SingleTransaction, null);
		final var data = List.of(1, 2, 3, 4, 5, 6);

		// start batch transaction, should be called once
		final var txDef = new DefaultTransactionDefinition(PROPAGATION_REQUIRES_NEW);
		expect(txManager.getTransaction(txDef)).andAnswer(() -> new SimpleTransactionStatus());

		// get the DB connection, disable auto-commit
		expect(dataSource.getConnection()).andReturn(jdbcConnection);
		jdbcConnection.setAutoCommit(false);
		expectLastCall();

		// prepare the load call
		expect(jdbcConnection.prepareCall(BULK_LOAD_SQL)).andReturn(jdbcStatement);

		// commit batch transactions
		txManager.commit(assertWith(txStatus -> {
			if ( txStatus instanceof SimpleTransactionStatus txs ) {
				txs.setCompleted();
			}
		}));

		// close statements
		expect(jdbcStatement.isClosed()).andReturn(false);
		jdbcStatement.close();
		expectLastCall();

		// close batch connections
		jdbcConnection.close();
		expectLastCall();

		// WHEN
		replayAll();
		try (TestContext ctx = new TestContext(txManager, dataSource, BULK_LOAD_SQL, opts, null)) {
			for ( Integer d : data ) {
				ctx.load(d);
			}
			ctx.commit();

			// THEN
			// @formatter:off
			then(ctx)
				.as("Context tracked loaded count equal to given datum")
				.returns((long)data.size(), from(TestContext::getLoadedCount))
				.as("Context tracked comitted count equal to given datum")
				.returns((long)data.size(), from(TestContext::getCommittedCount))
				.as("Loaded given datum")
				.returns(data, from(c -> c.loaded))
				;
			// @formatter:on
		}
	}

	@Test
	public void load_noTransaction() throws Exception {
		// GIVEN
		final var opts = new BasicBulkLoadingOptions(null, null, LoadingTransactionMode.NoTransaction,
				null);
		final var data = List.of(1, 2, 3, 4, 5, 6);

		// get the DB connection, disable auto-commit
		expect(dataSource.getConnection()).andReturn(jdbcConnection);
		jdbcConnection.setAutoCommit(true);
		expectLastCall();

		// prepare the load call
		expect(jdbcConnection.prepareCall(BULK_LOAD_SQL)).andReturn(jdbcStatement);

		// close statements
		expect(jdbcStatement.isClosed()).andReturn(false);
		jdbcStatement.close();
		expectLastCall();

		// close batch connections
		jdbcConnection.close();
		expectLastCall();

		// WHEN
		replayAll();
		try (TestContext ctx = new TestContext(txManager, dataSource, BULK_LOAD_SQL, opts, null)) {
			for ( Integer d : data ) {
				ctx.load(d);
			}
			ctx.commit();

			// THEN
			// @formatter:off
			then(ctx)
				.as("Context tracked loaded count equal to given datum")
				.returns((long)data.size(), from(TestContext::getLoadedCount))
				.as("Context tracked comitted count equal to given datum")
				.returns((long)data.size(), from(TestContext::getCommittedCount))
				.as("Loaded given datum")
				.returns(data, from(c -> c.loaded))
				;
			// @formatter:on
		}
	}

	@Test
	public void load_noTransaction_countsWhileLoading() throws Exception {
		// GIVEN
		final var opts = new BasicBulkLoadingOptions(null, null, LoadingTransactionMode.NoTransaction,
				null);

		// get the DB connection, enable auto-commit
		expect(dataSource.getConnection()).andReturn(jdbcConnection);
		jdbcConnection.setAutoCommit(true);

		// prepare the load call
		expect(jdbcConnection.prepareCall(BULK_LOAD_SQL)).andReturn(jdbcStatement);

		// close statement
		expect(jdbcStatement.isClosed()).andReturn(false);
		jdbcStatement.close();

		// close connection
		jdbcConnection.close();

		// WHEN
		replayAll();
		final List<Long> committedCounts = new ArrayList<>(8);
		try (TestContext ctx = new TestContext(null, dataSource, BULK_LOAD_SQL, opts, null)) {
			for ( Integer d : List.of(1, 2, 3) ) {
				ctx.load(d);
				committedCounts.add(ctx.getCommittedCount());
			}
		}

		// THEN
		// @formatter:off
		then(committedCounts)
			.as("Committed count increments with each entity")
			.containsExactly(1L, 2L, 3L)
			;
		// @formatter:on
	}

}
