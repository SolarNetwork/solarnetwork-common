/* ==================================================================
 * BulkLoadingContextSupport.java - 2/12/2020 12:16:37 pm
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

package net.solarnetwork.dao.jdbc;

import static net.solarnetwork.dao.BulkLoadingDao.LoadingTransactionMode.BatchTransactions;
import static net.solarnetwork.dao.BulkLoadingDao.LoadingTransactionMode.NoTransaction;
import static net.solarnetwork.dao.BulkLoadingDao.LoadingTransactionMode.SingleTransaction;
import static net.solarnetwork.dao.BulkLoadingDao.LoadingTransactionMode.TransactionCheckpoints;
import static net.solarnetwork.util.ObjectUtils.requireNonNullArgument;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.SqlProvider;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import net.solarnetwork.dao.BulkLoadingDao;
import net.solarnetwork.dao.BulkLoadingDao.LoadingExceptionHandler;
import net.solarnetwork.dao.BulkLoadingDao.LoadingOptions;

/**
 * Base implementation of {@link BulkLoadingDao.LoadingContext} for JDBC stored
 * procedure based implementations.
 *
 * <P>
 * This class handles the low-level transaction semantics for the load
 * operation, and relies on extending classes to implement the
 * {@link #doLoad(Object, PreparedStatement, long)} method to save each entity
 * into the backend database.
 * </p>
 *
 * @param <T>
 *        the entity type
 * @author matt
 * @version 1.2
 */
public abstract class JdbcBulkLoadingContextSupport<T>
		implements BulkLoadingDao.LoadingContext<T>, SqlProvider {

	/** The default batch size. */
	public static final int DEFAULT_BATCH_SIZE = 100;

	/** A class-level logger. */
	protected final Logger log = LoggerFactory.getLogger(getClass());

	/** The platform transaction manager. */
	protected final @Nullable PlatformTransactionManager txManager;

	private final DataSource dataSource;
	private final String sql;

	/** The loading options. */
	protected final LoadingOptions options;

	/** The exception handler. */
	protected final @Nullable LoadingExceptionHandler<T> exceptionHandler;

	/** The active transaction, or {@code null} if transactions not enabled. */
	protected final @Nullable TransactionStatus transaction;

	private final int batchSize;

	private long numLoaded;
	private long numCommitted;
	private @Nullable Connection con;
	private @Nullable PreparedStatement stmt;
	private @Nullable TransactionStatus batchTransaction;
	private @Nullable CountAwareCheckpoint transactionCheckpoint;
	private @Nullable T lastLoadedEntity;

	/**
	 * Constructor.
	 *
	 * @param txManager
	 *        the transaction manager
	 * @param dataSource
	 *        the data source
	 * @param sql
	 *        the SQL statement (or JDBC SQL call) to execute
	 * @param options
	 *        the options
	 * @param exceptionHandler
	 *        an exception handler
	 * @throws IllegalArgumentException
	 *         if {@code dataSource} or {@code sql} or {@code options} is
	 *         {@code null}, or {@code txManager} is {@code null} and the
	 *         {@code options.transactionMode} is not {@code NoTransaction}
	 */
	public JdbcBulkLoadingContextSupport(@Nullable PlatformTransactionManager txManager,
			DataSource dataSource, String sql, LoadingOptions options,
			@Nullable LoadingExceptionHandler<T> exceptionHandler) {
		super();
		this.txManager = txManager;
		this.dataSource = requireNonNullArgument(dataSource, "dataSource");
		this.sql = sql;
		this.options = requireNonNullArgument(options, "options");
		this.exceptionHandler = exceptionHandler;
		if ( options.getTransactionMode() != NoTransaction && txManager == null ) {
			throw new IllegalArgumentException(
					"The txManager argument must not be null when the transaction mode is "
							+ options.getTransactionMode());
		} else if ( txManager != null && (options.getTransactionMode() == SingleTransaction
				|| options.getTransactionMode() == TransactionCheckpoints) ) {
			log.debug("Starting new bulk load [{}] overall transaction", options.getName());
			DefaultTransactionDefinition txDef = new DefaultTransactionDefinition();
			txDef.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
			transaction = txManager.getTransaction(txDef);
		} else {
			transaction = null;
		}
		if ( options.getBatchSize() != null && options.getBatchSize() > 0 ) {
			this.batchSize = options.getBatchSize();
		} else {
			this.batchSize = DEFAULT_BATCH_SIZE;
		}

		this.numLoaded = 0;
	}

	private static class CountAwareCheckpoint {

		private final long count;
		private final Object savepoint;

		private CountAwareCheckpoint(Object savepoint, long count) {
			super();
			this.savepoint = savepoint;
			this.count = count;
		}
	}

	@Override
	public BulkLoadingDao.LoadingOptions getOptions() {
		return options;
	}

	@Override
	public long getLoadedCount() {
		return numLoaded;
	}

	@Override
	public long getCommittedCount() {
		return numCommitted;
	}

	/**
	 * Get the JDBC connection.
	 *
	 * @return the connection
	 * @throws SQLException
	 *         if any SQL error occurs
	 */
	protected Connection getConnection() throws SQLException {
		Connection c = this.con;
		if ( c != null ) {
			return c;
		}
		c = DataSourceUtils.getConnection(dataSource);
		c.setAutoCommit(options.getTransactionMode() == NoTransaction);
		this.con = c;
		return c;
	}

	private PreparedStatement getPreparedStatement() throws SQLException {
		if ( this.stmt != null ) {
			return this.stmt;
		}
		PreparedStatement ps = createJdbcStatement(getConnection());
		this.stmt = ps;
		return ps;

	}

	@Override
	public @Nullable T getLastLoadedEntity() {
		return lastLoadedEntity;
	}

	@Override
	public final void load(T entity) {
		lastLoadedEntity = entity;
		try {
			if ( options.getTransactionMode() == BatchTransactions ) {
				if ( numLoaded % batchSize == 0 ) {
					if ( batchTransaction != null ) {
						commit();
					}
					if ( txManager != null ) {
						log.debug("Starting new bulk load [{}] batch transaction @ row {}",
								options.getName(), numLoaded);
						DefaultTransactionDefinition txDef = new DefaultTransactionDefinition();
						txDef.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
						batchTransaction = txManager.getTransaction(txDef);
					}
				}
			}
			if ( doLoad(entity, getPreparedStatement(), numLoaded) ) {
				numLoaded++;
				if ( options.getTransactionMode() == NoTransaction ) {
					numCommitted++;
				}
			}
		} catch ( Exception e ) {
			if ( exceptionHandler != null ) {
				exceptionHandler.handleLoadingException(e, this);
			}
		}
	}

	/**
	 * Load a single entity.
	 *
	 * <p>
	 * Extending classes must implement this method to perform the actual saving
	 * of the entity to JDBC.
	 * </p>
	 *
	 * @param entity
	 *        the entity to load
	 * @param stmt
	 *        the statement to use
	 * @param index
	 *        the loading index
	 * @return {@literal true} if loaded
	 * @throws SQLException
	 *         if any SQL error occurs
	 */
	protected abstract boolean doLoad(T entity, PreparedStatement stmt, long index) throws SQLException;

	/**
	 * Test if a transaction checkpoint is available.
	 *
	 * @return {@code true} if a checkpoint has been set
	 */
	protected boolean hasCheckpoint() {
		return transactionCheckpoint != null;
	}

	/**
	 * Get the current batch transaction, if available.
	 *
	 * @return the transaction for the current batch, or {@code null} if not
	 *         started or batch transactions are not configured
	 */
	protected @Nullable TransactionStatus batchTransaction() {
		return batchTransaction;
	}

	@Override
	public void createCheckpoint() {
		if ( options.getTransactionMode() == TransactionCheckpoints && transaction != null
				&& !transaction.isCompleted() ) {
			Object checkpoint = transaction.createSavepoint();
			if ( transactionCheckpoint != null ) {
				transaction.releaseSavepoint(transactionCheckpoint.savepoint);
			}
			transactionCheckpoint = new CountAwareCheckpoint(checkpoint, numLoaded);
			numCommitted = numLoaded;
		}
	}

	@Override
	public void commit() {
		if ( txManager != null && batchTransaction != null ) {
			log.debug("Committing bulk load [{}] batch transaction @ row {}", options.getName(),
					numLoaded);
			txManager.commit(batchTransaction);
			batchTransaction = null;
		} else if ( txManager != null && transaction != null && !transaction.isCompleted() ) {
			log.debug("Committing bulk load [{}] overall transaction @ row {}", options.getName(),
					numLoaded);
			txManager.commit(transaction);
		}
		numCommitted = numLoaded;
		close();
		stmt = null;
		con = null;
	}

	@Override
	public void rollback() {
		if ( transactionCheckpoint != null && transaction != null ) {
			transaction.rollbackToSavepoint(transactionCheckpoint.savepoint);
			transaction.releaseSavepoint(transactionCheckpoint.savepoint);
			numLoaded = transactionCheckpoint.count;
			transactionCheckpoint = null;
		} else if ( txManager != null && batchTransaction != null && !batchTransaction.isCompleted() ) {
			batchTransaction.setRollbackOnly();
			txManager.rollback(batchTransaction);
			numLoaded = numCommitted;
			batchTransaction = null;
		} else if ( txManager != null && transaction != null && !transaction.isCompleted() ) {
			txManager.rollback(transaction);
			numLoaded = numCommitted;
		}
	}

	@Override
	public void close() {
		if ( stmt != null ) {
			try {
				if ( !stmt.isClosed() ) {
					stmt.close();
				}
			} catch ( SQLException e ) {
				log.warn("Error closing bulk loading statement", e);
			}
		}
		if ( txManager != null ) {
			try {
				if ( batchTransaction != null && !batchTransaction.isCompleted() ) {
					txManager.rollback(batchTransaction);
				} else if ( transaction != null && !transaction.isCompleted() ) {
					txManager.rollback(transaction);
				}
			} catch ( Exception e ) {
				log.warn("Error rolling back transaction", e);
			}
		}
		try {
			DataSourceUtils.releaseConnection(con, dataSource);
		} catch ( RuntimeException e ) {
			log.warn("Error closing bulk loading connection", e);
		}
	}

	/**
	 * Create the JDBC statement to use.
	 *
	 * <p>
	 * This implementation invokes {@link Connection#prepareCall(String)},
	 * passing {@link #getSql()}. Extending classes can override to customize
	 * this behavior.
	 * </p>
	 *
	 * @param con
	 *        the JDBC connection
	 * @return the statement
	 * @throws SQLException
	 *         if any SQL error occurs
	 */
	protected PreparedStatement createJdbcStatement(Connection con) throws SQLException {
		return con.prepareCall(getSql());
	}

	/**
	 * Get the transaction manager.
	 *
	 * @return the manager
	 */
	public @Nullable PlatformTransactionManager getTransactionManager() {
		return txManager;
	}

	/**
	 * Get the JDBC data source.
	 *
	 * @return the dataSource
	 */
	public DataSource getDataSource() {
		return dataSource;
	}

	/**
	 * Get the JDBC statement to use for bulk loading.
	 *
	 * {@inheritDoc}
	 */
	@Override
	public String getSql() {
		return sql;
	}

	/**
	 * Get the exception handler.
	 *
	 * @return the exceptionHandler
	 */
	public @Nullable LoadingExceptionHandler<T> getExceptionHandler() {
		return exceptionHandler;
	}

}
