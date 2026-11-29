package com.dhoon.transfertracker.external.production.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * MySQL advisory locks are connection-scoped. Keeping the connection open for
 * the task makes the lock safe across multiple application instances without
 * adding a table or a third-party scheduler dependency.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductionSchedulerLockExecutor {

    private static final String ACQUIRE_LOCK_SQL = "SELECT GET_LOCK(?, 0)";
    private static final String RELEASE_LOCK_SQL = "SELECT RELEASE_LOCK(?)";

    private final DataSource dataSource;

    /**
     * @return true when this instance acquired and executed the task.
     */
    public boolean runIfAvailable(String lockName, Runnable task) {

        try (Connection connection = dataSource.getConnection()) {
            if (!tryAcquire(connection, lockName)) {
                return false;
            }

            try {
                task.run();
                return true;
            } finally {
                release(connection, lockName);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "운영 스케줄러 잠금을 처리할 수 없습니다.",
                    exception
            );
        }
    }

    private boolean tryAcquire(Connection connection, String lockName) throws SQLException {

        try (PreparedStatement statement = connection.prepareStatement(ACQUIRE_LOCK_SQL)) {
            statement.setString(1, lockName);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getInt(1) == 1;
            }
        }
    }

    private void release(Connection connection, String lockName) {

        try (PreparedStatement statement = connection.prepareStatement(RELEASE_LOCK_SQL)) {
            statement.setString(1, lockName);
            statement.executeQuery();
        } catch (SQLException exception) {
            // Closing this connection releases the advisory lock even if this
            // explicit release fails, so preserve the original task outcome.
            log.warn("운영 스케줄러 잠금 해제 실패. lockName={}", lockName, exception);
        }
    }
}
