package com.fooddelivery.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Pooled JDBC connection utility backed by HikariCP (Phase 7).
 * Credentials & pool parameters come from AppConfig (cravekart.properties or env vars).
 */
public final class DBConnection {

    private static final String DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";
    private static volatile HikariDataSource dataSource;

    static {
        try {
            Class.forName(DRIVER_CLASS);
            initPool();
        } catch (ClassNotFoundException e) {
            throw new ExceptionInInitializerError(
                    "MySQL JDBC Driver not found. Add mysql-connector-j JAR to WEB-INF/lib or pom.xml: " + e.getMessage()
            );
        }
    }

    private DBConnection() {
    }

    private static synchronized void initPool() {
        if (dataSource != null && !dataSource.isClosed()) {
            return;
        }
        try {
            HikariConfig cfg = new HikariConfig();
            cfg.setPoolName("CraveKartHikariPool");
            cfg.setDriverClassName(DRIVER_CLASS);
            cfg.setJdbcUrl(AppConfig.get("db.url",
                    "jdbc:mysql://localhost:3306/food_delivery_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"));
            cfg.setUsername(AppConfig.get("db.username", "cravewave_app"));
            cfg.setPassword(AppConfig.get("db.password", "cravewave123"));
            cfg.setMaximumPoolSize(AppConfig.getInt("db.pool.max", 15));
            cfg.setMinimumIdle(AppConfig.getInt("db.pool.minIdle", 3));
            cfg.setConnectionTimeout(10_000L);
            cfg.setIdleTimeout(300_000L);
            cfg.setMaxLifetime(1_200_000L);
            cfg.addDataSourceProperty("cachePrepStmts", "true");
            cfg.addDataSourceProperty("prepStmtCacheSize", "250");
            cfg.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
            dataSource = new HikariDataSource(cfg);
        } catch (Throwable ex) {
            // Leave dataSource null so unit tests or offline tooling fail gracefully on getConnection()
            System.err.println("[DBConnection] HikariCP pool init deferred: " + ex.getMessage());
        }
    }

    /**
     * Borrows a pooled Connection from HikariCP (or opens direct fallback if pool unavailable).
     */
    public static Connection getConnection() throws SQLException {
        if (dataSource != null && !dataSource.isClosed()) {
            return dataSource.getConnection();
        }
        return DriverManager.getConnection(
                AppConfig.get("db.url", "jdbc:mysql://localhost:3306/food_delivery_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"),
                AppConfig.get("db.username", "cravewave_app"),
                AppConfig.get("db.password", "cravewave123"));
    }

    /**
     * Cleanly closes HikariCP pool on servlet container shutdown.
     */
    public static synchronized void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
