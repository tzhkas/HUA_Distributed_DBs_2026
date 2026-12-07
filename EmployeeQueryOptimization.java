import java.io.Console;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Scanner;
import java.util.Set;

public class EmployeeQueryOptimization {

    private static final int TOTAL_NEW_EMPLOYEES = 3000;
    private static final int BATCH_SIZE = 500;
    private static final String INDEX_NAME = "IDX_EMP_DNO_NAME";

    private static final String QUERY_SQL =
            "SELECT e.LNAME, e.FNAME, dl.DLOCATION " +
            "FROM EMPLOYEE e " +
            "JOIN DEPT_LOCATIONS dl ON e.DNO = dl.DNUMBER";

    private static final String QUERY_STATS_SQL =
            "SELECT /*+ GATHER_PLAN_STATISTICS */ e.LNAME, e.FNAME, dl.DLOCATION " +
            "FROM EMPLOYEE e " +
            "JOIN DEPT_LOCATIONS dl ON e.DNO = dl.DNUMBER";

    private static final String SELECTIVE_WHERE = " WHERE e.DNO = 5 AND e.LNAME = 'Smith'";

    private static final String[] FIRST_NAMES = {
        "Nikos", "Maria", "Giorgos", "Eleni", "Dimitris", "Sofia",
        "Kostas", "Anna", "Giannis", "Katerina", "Alexandros", "Lina",
        "Petros", "Vasiliki", "Christos", "Ioanna", "Panagiotis", "Christina"
    };

    private static final String[] LAST_NAMES = {
        "Papadopoulos", "Nikolaou", "Georgiou", "Vasileiou", "Dimitriou",
        "Oikonomou", "Karagiannis", "Pappas", "Smith", "Wallace",
        "Tzikas", "Alexiou", "Makris", "Sideris", "Kouris", "Mavridis"
    };

    private static final String[] STREETS = {
        "Panepistimiou", "Ermou", "Patision", "Kifisias", "Syggrou",
        "Vouliagmenis", "Mesogeion", "Alexandras", "Stadiou", "Akadimias"
    };

    private static final String[] CITIES = {
        "Athens", "Thessaloniki", "Patras", "Heraklion", "Larissa", "Kallithea"
    };

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        String url = readSetting("DB_URL", "JDBC URL (e.g. jdbc:oracle:thin:@host:1521/service): ", false, scanner);
        String user = readSetting("DB_USER", "DB Username: ", false, scanner);
        String password = readSetting("DB_PASSWORD", "DB Password: ", true, scanner);

        try (Connection conn = DriverManager.getConnection(url, user, password)) {
            System.out.println("Connected to Oracle DB.\n");

            resetPreviousRun(conn);
            insertRandomEmployees(conn);
            printEmployeeLocations(conn);
            showPlanBeforeIndex(conn);
            createIndexAndShowPlans(conn);

        } catch (SQLException e) {
            System.err.println("SQL error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static String readSetting(String envKey, String prompt, boolean hideInput, Scanner scanner) {
        String envVal = System.getenv(envKey);
        if (envVal != null && !envVal.isBlank()) {
            return envVal.trim();
        }
        Console console = System.console();
        if (hideInput && console != null) {
            char[] pw = console.readPassword(prompt);
            return pw == null ? "" : new String(pw);
        }
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    // Clean up any synthetic employees and index from a previous run
    private static void resetPreviousRun(Connection conn) throws SQLException {
        dropIndexIfExists(conn, INDEX_NAME);
        String baselineSsns = "888665555, 333445555, 123456789, 987654321, 999887777, 666884444, 453453453, 987987987";
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("UPDATE EMPLOYEE SET SUPERSSN = NULL WHERE SSN NOT IN (" + baselineSsns + ")");
            int deleted = st.executeUpdate("DELETE FROM EMPLOYEE WHERE SSN NOT IN (" + baselineSsns + ")");
            if (deleted > 0) {
                System.out.println("Cleaned up " + deleted + " synthetic employees from previous run.\n");
            }
        }
    }

    // 1) Insert 3,000 random employees respecting all schema constraints
    private static void insertRandomEmployees(Connection conn) throws SQLException {
        System.out.println("=== 1. Insert 3,000 Random Employees ===");
        int beforeCount = countEmployees(conn);
        System.out.println("COUNT before insert: " + beforeCount);

        List<Integer> deptNumbers = getDepartmentNumbers(conn);
        if (deptNumbers.isEmpty()) {
            throw new SQLException("DEPARTMENT table is empty.");
        }

        List<Long> supervisorPool = new ArrayList<>();
        Set<Long> usedSsns = getExistingSsns(conn, supervisorPool);

        String sql = "INSERT INTO EMPLOYEE (FNAME, MINIT, LNAME, SSN, BDATE, ADDRESS, SEX, SALARY, SUPERSSN, DNO) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        Random rand = new Random();
        boolean prevAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < TOTAL_NEW_EMPLOYEES; i++) {
                long ssn = nextUniqueSsn(rand, usedSsns);
                String fname = FIRST_NAMES[rand.nextInt(FIRST_NAMES.length)];
                String minit = String.valueOf((char) ('A' + rand.nextInt(26)));
                String lname = LAST_NAMES[rand.nextInt(LAST_NAMES.length)];
                LocalDate bdate = LocalDate.of(1960 + rand.nextInt(43), 1 + rand.nextInt(12), 1 + rand.nextInt(28));

                String address = (1 + rand.nextInt(200)) + " " +
                        STREETS[rand.nextInt(STREETS.length)] + ", " +
                        CITIES[rand.nextInt(CITIES.length)];
                if (address.length() > 50) {
                    address = address.substring(0, 50);
                }

                String sex = rand.nextBoolean() ? "M" : "F";
                int salary = 20000 + rand.nextInt(75001);
                int dno = deptNumbers.get(rand.nextInt(deptNumbers.size()));

                ps.setString(1, fname);
                ps.setString(2, minit);
                ps.setString(3, lname);
                ps.setLong(4, ssn);
                ps.setDate(5, Date.valueOf(bdate));
                ps.setString(6, address);
                ps.setString(7, sex);
                ps.setInt(8, salary);

                if (!supervisorPool.isEmpty() && rand.nextDouble() < 0.85) {
                    long superSsn = supervisorPool.get(rand.nextInt(supervisorPool.size()));
                    ps.setLong(9, superSsn);
                } else {
                    ps.setNull(9, Types.NUMERIC);
                }
                ps.setInt(10, dno);

                ps.addBatch();
                supervisorPool.add(ssn);

                if ((i + 1) % BATCH_SIZE == 0) {
                    ps.executeBatch();
                }
            }
            ps.executeBatch();
            conn.commit();
        } catch (SQLException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(prevAutoCommit);
        }

        int afterCount = countEmployees(conn);
        System.out.println("COUNT after insert:  " + afterCount);
        System.out.println("Inserted rows:       " + (afterCount - beforeCount));
    }

    private static int countEmployees(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM EMPLOYEE")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static List<Integer> getDepartmentNumbers(Connection conn) throws SQLException {
        List<Integer> dnos = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT DNUMBER FROM DEPARTMENT ORDER BY DNUMBER")) {
            while (rs.next()) {
                dnos.add(rs.getInt(1));
            }
        }
        return dnos;
    }

    private static Set<Long> getExistingSsns(Connection conn, List<Long> list) throws SQLException {
        Set<Long> set = new HashSet<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT SSN FROM EMPLOYEE")) {
            while (rs.next()) {
                long ssn = rs.getLong(1);
                set.add(ssn);
                list.add(ssn);
            }
        }
        return set;
    }

    private static long nextUniqueSsn(Random rand, Set<Long> usedSsns) {
        long ssn;
        do {
            ssn = 100_000_000L + (long) (rand.nextDouble() * 900_000_000L);
        } while (!usedSsns.add(ssn));
        return ssn;
    }

    // 2) Print LNAME, FNAME, DLOCATION for every employee with a department
    private static void printEmployeeLocations(Connection conn) throws SQLException {
        System.out.println("\n=== 2. Employee Department Locations ===");
        int rows = 0;
        System.out.printf("%-20s | %-20s | %-20s%n", "LNAME", "FNAME", "DLOCATION");
        System.out.println("------------------------------------------------------------------");

        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(QUERY_SQL)) {
            while (rs.next()) {
                rows++;
                System.out.printf("%-20s | %-20s | %-20s%n",
                        rs.getString("LNAME"),
                        rs.getString("FNAME"),
                        rs.getString("DLOCATION"));
            }
        }
        System.out.println("Total rows: " + rows);
    }

    // 3) Execution plan before creating any extra index
    private static void showPlanBeforeIndex(Connection conn) throws SQLException {
        System.out.println("\n=== 3. Execution Plan (Before Index) ===");
        dropIndexIfExists(conn, INDEX_NAME);
        refreshStats(conn);
        runAndPrintPlan(conn, QUERY_STATS_SQL, QUERY_SQL);
    }

    // 4) Create composite covering index and compare execution plans
    private static void createIndexAndShowPlans(Connection conn) throws SQLException {
        System.out.println("\n=== 4. Create Index & Compare Execution Plans ===");
        String ddl = "CREATE INDEX " + INDEX_NAME + " ON EMPLOYEE (DNO, LNAME, FNAME)";
        try (Statement st = conn.createStatement()) {
            st.execute(ddl);
            System.out.println("Created index: " + ddl);
        }
        refreshStats(conn);

        System.out.println("\n--- After Index (Full Query) ---");
        runAndPrintPlan(conn, QUERY_STATS_SQL, QUERY_SQL);

        System.out.println("\n--- After Index (Selective WHERE:" + SELECTIVE_WHERE + ") ---");
        String selectiveStatsSql = QUERY_STATS_SQL + SELECTIVE_WHERE;
        String selectivePlainSql = QUERY_SQL + SELECTIVE_WHERE;
        runAndPrintPlan(conn, selectiveStatsSql, selectivePlainSql);
    }

    private static void dropIndexIfExists(Connection conn, String indexName) {
        try (Statement st = conn.createStatement()) {
            st.execute("DROP INDEX " + indexName);
        } catch (SQLException ignored) {
            // Index does not exist yet
        }
    }

    private static void refreshStats(Connection conn) {
        try (Statement st = conn.createStatement()) {
            st.execute("BEGIN " +
                    "DBMS_STATS.GATHER_TABLE_STATS(USER, 'EMPLOYEE'); " +
                    "DBMS_STATS.GATHER_TABLE_STATS(USER, 'DEPT_LOCATIONS'); " +
                    "END;");
        } catch (SQLException e) {
            System.out.println("Could not refresh stats: " + e.getMessage().trim());
        }
    }

    private static void runAndPrintPlan(Connection conn, String statsQuery, String plainQuery) throws SQLException {
        long startNs = System.nanoTime();
        int rows = 0;
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(statsQuery)) {
            while (rs.next()) {
                rows++;
            }
        }
        double ms = (System.nanoTime() - startNs) / 1_000_000.0;
        System.out.printf("Fetched rows: %d | Elapsed time: %.2f ms%n", rows, ms);

        boolean gotValidCursorPlan = false;
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT PLAN_TABLE_OUTPUT FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL, NULL, 'ALLSTATS LAST +COST +BYTES'))")) {
            StringBuilder sb = new StringBuilder();
            while (rs.next()) {
                String line = rs.getString(1);
                sb.append(line).append(System.lineSeparator());
                if (line != null && line.contains("Plan hash value")) {
                    gotValidCursorPlan = true;
                }
            }
            if (gotValidCursorPlan) {
                System.out.println("\n[DBMS_XPLAN.DISPLAY_CURSOR]");
                System.out.print(sb);
            }
        } catch (SQLException e) {
            System.out.println("DISPLAY_CURSOR unavailable (" + e.getMessage().trim() + ")");
        }

        if (!gotValidCursorPlan) {
            try (Statement st = conn.createStatement()) {
                st.execute("EXPLAIN PLAN FOR " + plainQuery);
                try (ResultSet rs = st.executeQuery("SELECT PLAN_TABLE_OUTPUT FROM TABLE(DBMS_XPLAN.DISPLAY())")) {
                    System.out.println("\n[DBMS_XPLAN.DISPLAY]");
                    while (rs.next()) {
                        System.out.println(rs.getString(1));
                    }
                }
            }
        }
    }
}
