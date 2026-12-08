import java.sql.SQLException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.HashSet;
import java.util.Set;
import java.time.LocalDate;
import java.sql.Date;
import java.sql.PreparedStatement;

public class ErgasiaBD {
    public static void main(String[] args) {
        //Stoixeia syndesis me thn vasi dedomenwn Oracle
        String url = "jdbc:oracle:thin:@//localhost:1521/xepdb1";
        String username = System.getenv("DB_USER");
        String password = System.getenv("DB_PASSWORD");

        //Sindesi me ti vasi mesw JDBC  
        try(Connection conn = DriverManager.getConnection(url, username, password)) {
            System.out.println("Connection successfull!");
            
            //Elegxos an exei pragmatopoihthei i eisagogi
            boolean insertEmployees = false;
            if (insertEmployees) {


                //Metrisi arithmou ergazomenon prin tin eisagwgi 3000 neon ergazomenon
                String sql = "SELECT COUNT(*) FROM EMPLOYEE";
                try(Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
                    if (rs.next()) {
                        System.out.println("Employees before insertion: " + rs.getInt(1));
                    }
                }

                //Diavazei tmimata apo tin vasi kai ta apothikeuei sthn lista
                List<Integer> departments = new ArrayList<>();
                String deptSql = "SELECT DNUMBER FROM DEPARTMENT";
                try(Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(deptSql)) {
                    while (rs.next()) {
                        departments.add(rs.getInt("DNUMBER"));
                    }
                }
                System.out.println("Available departments: " + departments);

                //Anaktisi SSN uparxontwn ergazomenwn gia tis epilogi egkyrwn proistamenwn
                List<Long> supervisors = new ArrayList<>();
                String supSql = "SELECT SSN FROM EMPLOYEE";
                try(Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(supSql)) {
                    while (rs.next()) {
                        supervisors.add(rs.getLong("SSN"));
                    }
                }
                System.out.println("Available supervisors: " + supervisors);

                //Dimiourgia antikeimenou gia tuxaies times
                Random random = new Random();

                //Pinakes me pithana onomata kai epitheta
                String[] firstNames = {"Maria", "Anna", "Eleni", "Nikos", "Giorgos", "Kostas", "Sofia", "Dimitris", "Katerina", 
                "Petros", "Alexandros", "Vasilis", "Ioanna", "Christina", "Eirini", "Panagiotis", "Michalis", "Stavros", "Andreas", 
                "Manolis", "Dimitra", "Georgia", "Vasiliki", "Anastasia", "Angeliki", "Antonis", "Christos", "Giannis", "Marios", 
                "Pavlos", "Despoina", "Niki", "Marina", "Eftychia", "Athina", "Spyros", "Stefanos", "Ilias", "Thomas", "Filippos",
                "Melina", "Danai", "Natalia", "Eva", "Olga", "Orestis", "Achilleas", "Leonidas", "Sotiris", "Aris" };

                String[] lastNames = {"Papadopoulos", "Nikolaou", "Georgiou", "Dimitriou", "Ioannou", "Konstantinou", "Alexiou", "Pappas", "Antoniou", 
                "Vasileiou", "Karagiannis", "Oikonomou", "Christodoulou", "Stavrou", "Petrou", "Michailidis", "Andreou", "Sotiriou", "Theodorou", 
                "Panagiotou", "Karakostas", "Katsaros", "Makris", "Raptis", "Karras", "Lazarou", "Manolis", "Pavlidis", "Vlachos", "Kouris",
                "Zervas", "Lykos", "Kanelos", "Mavros", "Sarris", "Kokkinos", "Petridis", "Angelopoulos", "Athanasiou", "Kalogirou", "Markou", 
                "Kostopoulos", "Kiriakou", "Stefanou", "Spirou", "Grigoriou", "Daskalakis", "Kritikos", "Mylonas", "Fotiou"};

                //Apothikeusi ton SSN pou xrisimopoiountai idi
                Set<Long> usedSSNs = new HashSet<>(supervisors);

                //Pinakas me pithanes poleis diamonis
                String[] cities = {"Athens", "Piraeus", "Thessaloniki", "Patras", "Larissa", "Volos", "Kalamata", "Ioannina", "Chania", "Heraklion"};

                //Pinakas me pithanes odous
                String[] streets = {"Solonos", "Ermou", "Athinas", "Patision", "Stadiou", "Panepistimiou", "Venizelou", "Sokratous", "Ippokratous", "Akadimias"};

                //SQL entoli gia eisagwgi neou ergazomenou
                String insertSql = "INSERT INTO EMPLOYEE (FNAME, MINIT, LNAME, SSN, BDATE, ADDRESS, SEX, SALARY, SUPERSSN, DNO) VALUES (?,?,?,?,?,?,?,?,?,?)";

                //Apenergopoihsh aftomatis apothikeusis allagwm
                conn.setAutoCommit(false);

                //Proetoimasia tis SQL entolis gia eisagwgi
                try(PreparedStatement pstmt = conn.prepareStatement(insertSql)) {
                    //Eisagwgi 3000 tuxaion ergazomenon
                    for (int i = 0; i < 3000; i++) {
                        //Dimiourgia monadikou tuxaiou SSN me elegxo an xrhsimopoieitai idi
                        long ssn;
                        do{
                            ssn = 100000000L + random.nextInt(900000000);
                        } while (usedSSNs.contains(ssn));
                        //Apothikeusi SSN sto sunolo xrisimopoihmenwn SSN
                        usedSSNs.add(ssn);

                        //Tuxaia epilogi onomatos, epithetou kai arxikou mesaiou onomatos
                        String fname = firstNames[random.nextInt(firstNames.length)];
                        String lname = lastNames[random.nextInt(lastNames.length)];
                        String minit = String.valueOf((char) ('A' + random.nextInt(26)));

                        //Dimiourgia tuxaia imerominia gennisis 
                        int year = 1965 + random.nextInt(41); //1965-2005
                        int month = 1 + random.nextInt(12);
                        int day = 1 + random.nextInt(28); //Apo 1-28 gia na apofeygoume provlimata me tous mines
                        LocalDate birthDate = LocalDate.of(year, month, day);
                        
                        //Dimiourgia tuxaias dieuthynsis
                        String city = cities[random.nextInt(cities.length)];
                        String street = streets[random.nextInt(streets.length)];
                        String address = street + " " + (1 + random.nextInt(200)) + ", " + city;

                        //Tuxaia epilogi fyllou
                        String sex = random.nextBoolean() ? "M" : "F";

                        //Dimiourgia tuxaias misthodosias
                        double salary = 20000 + random.nextInt(60001); //20000-80000

                        //Tuxaia epilogi yparxontos tmimatos
                        int dno = departments.get(random.nextInt(departments.size()));

                        //Tuxaia epilogi yparxontos proistamenou
                        long superSSN = supervisors.get(random.nextInt(supervisors.size()));

                        //Antistoixisi twn timwn stis parametrous tis SQL entolis
                        pstmt.setString(1, fname);
                        pstmt.setString(2, minit);
                        pstmt.setString(3, lname);
                        pstmt.setLong(4, ssn);
                        pstmt.setDate(5, Date.valueOf(birthDate));
                        pstmt.setString(6, address);
                        pstmt.setString(7, sex);
                        pstmt.setDouble(8, salary);
                        pstmt.setLong(9, superSSN);
                        pstmt.setInt(10, dno);

                        //Prosthesi tou neou ergazomenou sto batch
                        pstmt.addBatch();


                    }
                    //Maziki ektelesi twn 3000 entolwn INSERT
                    pstmt.executeBatch();

                    //Oristiki apothikeusi twn allagwn sti vasi
                    conn.commit();
                    System.out.println("3000 employees inserted successfully!");
                }catch (SQLException e){
                    //Akyrosi allagwn se periptwsi sfalmatos
                    conn.rollback();
                    throw e;
                }
                //Metrisi arithmou ergazomenon meta tin eisagwgi 3000 neon ergazomenon
                try(Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
                    if (rs.next()) {
                        System.out.println("Employees after insertion: " + rs.getInt(1));
                    }
                }
            }

            //Enimerosi statistikwn twn pinakwn
            try(Statement stmt = conn.createStatement()) {
                stmt.executeUpdate("BEGIN DBMS_STATS.GATHER_TABLE_STATS(NULL, 'EMPLOYEE'); "+
                "DBMS_STATS.GATHER_TABLE_STATS(NULL, 'DEPT_LOCATIONS'); END;");
                System.out.println("Statistics updated successfully!");
            }

            //Diagrafi twn evretiriwn pou uparxoun idi
            String[] indexes = {"IDX_EMPLOYEE_DNO","IDX_EMPLOYEE_DNO_NAMES"};
            for(String index : indexes){
                try(Statement stmt = conn.createStatement()){
                    stmt.executeUpdate("DROP INDEX " + index);
                } catch (SQLException e){
                    //An to evretirio den iparxei sunexizoume kanonika
                    if (e.getErrorCode() != 1418) {
                        throw e;
                    }
                }
            }

            //----2o zitoumeno: Emfanisi ergazomenwn kai topothesiwn tmimatwn----
            String employeeQuery =  "SELECT /*+ GATHER_PLAN_STATISTICS */ /* BASELINE */" + 
                                    "E.LNAME, E.FNAME, DL.DLOCATION " +
                                    "FROM EMPLOYEE E " +
                                    "INNER JOIN DEPT_LOCATIONS DL " +
                                    "ON E.DNO = DL.DNUMBER ";

            //Ektelesi eperwtisis kai emfanisi apotelesmatwn
            try(Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(employeeQuery)) {
                int rowCount = 0;

                while (rs.next()) {
                    String fname = rs.getString("FNAME");
                    String lname = rs.getString("LNAME");
                    String location = rs.getString("DLOCATION");

                    System.out.println(lname + " | " + fname + " | " + location);

                    rowCount++;
                }

                System.out.println("Total rows: " + rowCount);
            }

            //----3o zitoumeno: Emfanisi planou ektelesis----
            //Anaktisi palnou ektelesis kai statistikwn
            String planQuery =  "SELECT PLAN_TABLE_OUTPUT " +
                                "FROM TABLE(DBMS_XPLAN.DISPLAY_CURSOR(" +
                                "NULL, NULL, 'ALLSTATS LAST +COST'))";
            //Ektelesi eperwtisis gia plano ektelesis 
            try(Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(planQuery)) {
                System.out.println("\n--- Execution Plan ---");

                while (rs.next()) {
                    System.out.println(rs.getString("PLAN_TABLE_OUTPUT"));
                }
            }

            //----4o zitoumeno: Dimiourgia euretiriou kai sugkrisi----
            //Dimiourgia sinthetou evetiriou 
            String createIndexQuery = "CREATE INDEX IDX_EMPLOYEE_DNO_NAMES " +
                                    "ON EMPLOYEE (DNO, LNAME, FNAME)";
            //Ektelesi entolis dimiourgias evretiriou
            try(Statement stmt = conn.createStatement()) {
                stmt.executeUpdate(createIndexQuery);
                System.out.println("\nIndex created successfully!");
            }

            //Epanektelesi tis idias eperotisis meta to evretirio
            try(Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(employeeQuery)) {
                int rowCount = 0;

                while (rs.next()) {
                    rowCount++;
                }

                System.out.println("Total rows after index:  " + rowCount);
            }

            //Ektyposi tou neou execution plan meta to evretirio
            try(Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(planQuery)) {
                System.out.println("\n--- Execution Plan After Index ---");

                while (rs.next()) {
                    System.out.println(rs.getString("PLAN_TABLE_OUTPUT"));
                }
            }
        
        } catch (SQLException e) {
            System.out.println("Database error!");
            e.printStackTrace();
        }
    }    
}
