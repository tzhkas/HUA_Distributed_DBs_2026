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

public class ErgasiaBD {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        // Stoixeia syndesis (env vars h apo pliktrologio gia na min mpoun kwdikoi ston kwdika)
        String url = readParam("DB_URL", "JDBC URL (px jdbc:oracle:thin:@oracle12c.hua.gr:1521:orcl): ", false, scanner);
        String username = readParam("DB_USER", "Username: ", false, scanner);
        String password = readParam("DB_PASSWORD", "Password: ", true, scanner);

        try (Connection conn = DriverManager.getConnection(url, username, password)) {
            System.out.println("Connected to database!");

            // Svino palia evretiria an uparxoun apo proigoumeni ektelesi
            String[] oldIndexes = {"IDX_EMPLOYEE_DNO", "IDX_EMPLOYEE_DNO_NAMES", "IDX_EMP_DNO_NAME"};
            for (String idx : oldIndexes) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.executeUpdate("DROP INDEX " + idx);
                } catch (SQLException e) {
                    if (e.getErrorCode() != 1418) { // ORA-01418 = den uparxei to index
                        throw e;
                    }
                }
            }

            // Katharismos tyxaiwn ergazomenwn apo proigoumeni ektelesi (kratame tous 8 arxikous)
            String ogSsns = "888665555, 333445555, 123456789, 987654321, 999887777, 666884444, 453453453, 987987987";
            String cleanupWhere = "SSN NOT IN (" + ogSsns + ") "
                    + "AND SSN NOT IN (SELECT MGRSSN FROM DEPARTMENT WHERE MGRSSN IS NOT NULL) "
                    + "AND SSN NOT IN (SELECT ESSN FROM DEPENDENT) "
                    + "AND SSN NOT IN (SELECT ESSN FROM WORKS_ON)";
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("UPDATE EMPLOYEE SET SUPERSSN = NULL WHERE " + cleanupWhere);
                int removed = stmt.executeUpdate("DELETE FROM EMPLOYEE WHERE " + cleanupWhere);
                if (removed > 0) {
                    System.out.println("Removed " + removed + " employees from previous run.");
                }
            }

            // 1o erwtima: Eisagwgi 3000 tyxaiwn ergazomenwn me PreparedStatement
            String countSql = "SELECT COUNT(*) FROM EMPLOYEE";
            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(countSql)) {
                if (rs.next()) {
                    System.out.println("Employees before insertion: " + rs.getInt(1));
                }
            }

            // Pairnoume ta uparxonta tmimata
            List<Integer> departments = new ArrayList<>();
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT DNUMBER FROM DEPARTMENT")) {
                while (rs.next()) {
                    departments.add(rs.getInt("DNUMBER"));
                }
            }
            if (departments.isEmpty()) {
                throw new SQLException("Den vrethikan tmimata ston pinaka DEPARTMENT.");
            }

            // Pairnoume ta uparxonta SSN gia egkyrous proistamenous kai gia na min exoume diplotypa
            List<Long> supervisors = new ArrayList<>();
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT SSN FROM EMPLOYEE")) {
                while (rs.next()) {
                    supervisors.add(rs.getLong("SSN"));
                }
            }
            Set<Long> usedSsns = new HashSet<>(supervisors);

            Random rand = new Random();

            String[] firstNames = {
                "Maria", "Anna", "Eleni", "Nikos", "Giorgos", "Kostas", "Sofia", "Dimitris", "Katerina",
                "Petros", "Alexandros", "Vasilis", "Ioanna", "Christina", "Eirini", "Panagiotis", "Michalis",
                "Stavros", "Andreas", "Manolis", "Dimitra", "Georgia", "Vasiliki", "Anastasia", "Angeliki",
                "Antonis", "Christos", "Giannis", "Marios", "Pavlos", "Despoina", "Niki", "Marina",
                "Eftychia", "Athina", "Spyros", "Stefanos", "Ilias", "Thomas", "Filippos",
                "Melina", "Danai", "Natalia", "Eva", "Olga", "Orestis", "Achilleas", "Leonidas", "Sotiris", "Aris"
            };

            String[] lastNames = {
                "Papadopoulos", "Nikolaou", "Georgiou", "Dimitriou", "Ioannou", "Konstantinou", "Alexiou",
                "Pappas", "Antoniou", "Vasileiou", "Karagiannis", "Oikonomou", "Christodoulou", "Stavrou",
                "Petrou", "Michailidis", "Andreou", "Sotiriou", "Theodorou", "Panagiotou", "Karakostas",
                "Katsaros", "Makris", "Raptis", "Karras", "Lazarou", "Manolis", "Pavlidis", "Vlachos", "Kouris",
                "Zervas", "Lykos", "Kanelos", "Mavros", "Sarris", "Kokkinos", "Petridis", "Angelopoulos",
                "Athanasiou", "Kalogirou", "Markou", "Kostopoulos", "Kiriakou", "Stefanou", "Spirou",
                "Grigoriou", "Daskalakis", "Kritikos", "Mylonas", "Fotiou"
            };

            String[] cities = {
                "Athens", "Piraeus", "Thessaloniki", "Patras", "Larissa",
                "Volos", "Kalamata", "Ioannina", "Chania", "Heraklion"
            };

            String[] streets = {
                "Solonos", "Ermou", "Athinas", "Patision", "Stadiou",
                "Panepistimiou", "Venizelou", "Sokratous", "Ippokratous", "Akadimias"
            };

            String insertSql = "INSERT INTO EMPLOYEE (FNAME, MINIT, LNAME, SSN, BDATE, ADDRESS, SEX, SALARY, SUPERSSN, DNO) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

            conn.setAutoCommit(false);
            try (PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
                for (int i = 0; i < 3000; i++) {
                    long ssn;
                    do {
                        ssn = 100000000L + rand.nextInt(900000000);
                    } while (!usedSsns.add(ssn));

                    String fname = firstNames[rand.nextInt(firstNames.length)];
                    String lname = lastNames[rand.nextInt(lastNames.length)];
                    String minit = String.valueOf((char) ('A' + rand.nextInt(26)));

                    int year = 1965 + rand.nextInt(41);
                    int month = 1 + rand.nextInt(12);
                    int day = 1 + rand.nextInt(28);
                    LocalDate bdate = LocalDate.of(year, month, day);

                    String address = streets[rand.nextInt(streets.length)] + " "
                            + (1 + rand.nextInt(200)) + ", "
                            + cities[rand.nextInt(cities.length)];
                    if (address.length() > 50) {
                        address = address.substring(0, 50);
                    }

                    String sex = rand.nextBoolean() ? "M" : "F";
                    int salary = 20000 + rand.nextInt(60001);
                    int dno = departments.get(rand.nextInt(departments.size()));

                    pstmt.setString(1, fname);
                    pstmt.setString(2, minit);
                    pstmt.setString(3, lname);
                    pstmt.setLong(4, ssn);
                    pstmt.setDate(5, Date.valueOf(bdate));
                    pstmt.setString(6, address);
                    pstmt.setString(7, sex);
                    pstmt.setInt(8, salary);

                    if (!supervisors.isEmpty() && rand.nextDouble() < 0.9) {
                        long superSsn = supervisors.get(rand.nextInt(supervisors.size()));
                        pstmt.setLong(9, superSsn);
                    } else {
                        pstmt.setNull(9, Types.NUMERIC);
                    }
                    pstmt.setInt(10, dno);

                    pstmt.addBatch();
                }

                pstmt.executeBatch();
                conn.commit();
                System.out.println("Inserted 3000 employees.");
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }

            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(countSql)) {
                if (rs.next()) {
                    System.out.println("Employees after insertion: " + rs.getInt(1));
                }
            }

            // Enimerwsi statistikwn gia ton optimizer
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("BEGIN DBMS_STATS.GATHER_TABLE_STATS(USER, 'EMPLOYEE'); "
                        + "DBMS_STATS.GATHER_TABLE_STATS(USER, 'DEPT_LOCATIONS'); END;");
                System.out.println("Stats updated.");
            } catch (SQLException e) {
                System.out.println("Stats skipped: " + e.getMessage().trim());
            }

            // 2o erwtima: Epwnymo, onoma kai topothesia tmimatos
            String query = "SELECT E.LNAME, E.FNAME, DL.DLOCATION "
                    + "FROM EMPLOYEE E "
                    + "INNER JOIN DEPT_LOCATIONS DL ON E.DNO = DL.DNUMBER";

            String statsQuery = "SELECT /*+ GATHER_PLAN_STATISTICS */ E.LNAME, E.FNAME, DL.DLOCATION "
                    + "FROM EMPLOYEE E "
                    + "INNER JOIN DEPT_LOCATIONS DL ON E.DNO = DL.DNUMBER";

            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(query)) {
                int count = 0;
                while (rs.next()) {
                    System.out.println(rs.getString("LNAME") + " | "
                            + rs.getString("FNAME") + " | "
                            + rs.getString("DLOCATION"));
                    count++;
                }
                System.out.println("Total rows: " + count);
            }

            // 3o erwtima: Plano ektelesis prin to evretirio (xwris println gia swsti xronometrisi)
            long t1 = System.nanoTime();
            int rowsBefore = 0;
            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(statsQuery)) {
                while (rs.next()) {
                    rowsBefore++;
                }
            }
            double msBefore = (System.nanoTime() - t1) / 1_000_000.0;
            System.out.println("\nBefore index -> rows: " + rowsBefore + ", time: " + String.format("%.2f", msBefore) + " ms");
            System.out.println("\n--- Execution Plan (Before Index) ---");
            showPlan(conn, query);

            // 4o erwtima: Syntheto evretirio kai neo plano ektelesis
            String createIdx = "CREATE INDEX IDX_EMPLOYEE_DNO_NAMES ON EMPLOYEE (DNO, LNAME, FNAME)";
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate(createIdx);
                System.out.println("\nCreated index: IDX_EMPLOYEE_DNO_NAMES");
            }

            long t2 = System.nanoTime();
            int rowsAfter = 0;
            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(statsQuery)) {
                while (rs.next()) {
                    rowsAfter++;
                }
            }
            double msAfter = (System.nanoTime() - t2) / 1_000_000.0;
            System.out.println("After index -> rows: " + rowsAfter + ", time: " + String.format("%.2f", msAfter) + " ms");
            System.out.println("\n--- Execution Plan (After Index) ---");
            showPlan(conn, query);

            // Epipleon periptwsi me epilektiko WHERE (INDEX RANGE SCAN)
            String whereClause = " WHERE E.DNO = 5 AND E.LNAME = 'Papadopoulos'";
            long t3 = System.nanoTime();
            int rowsSel = 0;
            try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(statsQuery + whereClause)) {
                while (rs.next()) {
                    rowsSel++;
                }
            }
            double msSel = (System.nanoTime() - t3) / 1_000_000.0;
            System.out.println("\nSelective WHERE -> rows: " + rowsSel + ", time: " + String.format("%.2f", msSel) + " ms");
            System.out.println("\n--- Execution Plan (After Index + WHERE) ---");
            showPlan(conn, query + whereClause);

        } catch (SQLException e) {
            System.out.println("Database error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static String readParam(String envName, String prompt, boolean secret, Scanner scanner) {
        String val = System.getenv(envName);
        if (val != null && !val.trim().isEmpty()) {
            return val.trim();
        }
        Console console = System.console();
        if (secret && console != null) {
            char[] pass = console.readPassword(prompt);
            return pass == null ? "" : new String(pass);
        }
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    private static void showPlan(Connection conn, String plainQuery) throws SQLException {
        String cursorSql = "SELECT PLAN_TABLE_OUTPUT FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(NULL, NULL, 'ALLSTATS LAST +COST'))";
        boolean ok = false;

        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(cursorSql)) {
            StringBuilder out = new StringBuilder();
            while (rs.next()) {
                String line = rs.getString("PLAN_TABLE_OUTPUT");
                out.append(line).append("\n");
                if (line != null && line.contains("Plan hash value")) {
                    ok = true;
                }
            }
            if (ok) {
                System.out.print(out);
            }
        } catch (SQLException e) {
            // An den exoume dikaiwmata sta V$ views pame me EXPLAIN PLAN
        }

        if (!ok) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("EXPLAIN PLAN FOR " + plainQuery);
                try (ResultSet rs = stmt.executeQuery("SELECT PLAN_TABLE_OUTPUT FROM TABLE(DBMS_XPLAN.DISPLAY())")) {
                    while (rs.next()) {
                        System.out.println(rs.getString("PLAN_TABLE_OUTPUT"));
                    }
                }
            }
        }
    }
}
