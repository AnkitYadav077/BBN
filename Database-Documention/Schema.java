import java.sql.*;
import java.util.*;

/**
 * Prints the live database schema as a Mermaid erDiagram: every table, every column with its type and
 * PK / FK / UK marker, and every foreign key as a relationship. created_by_id and
 * last_modified_by_id sit on almost every table, so they are marked FK but not drawn.
 * <p>
 * It reads the database rather than the entity classes, so the diagram shows what MySQL actually
 * holds. Run it after a schema change to redraw erp-database.mmd, then render the picture:
 *
 * <pre>
 * java -cp ~/.m2/repository/com/mysql/mysql-connector-j/9.7.0/mysql-connector-j-9.7.0.jar  *      Schema.java &gt; erp-database.mmd
 * mmdc -p puppeteer.json -i erp-database.mmd -o erp-database.svg -b white
 * mmdc -p puppeteer.json -i erp-database.mmd -o erp-database.png -b white --size 3920
 * </pre>
 *
 * Two flags worth explaining, because leaving either off produces a picture that looks fine
 * until you try to read it.
 * <p>
 * {@code --size 3920} is the width. Without it mermaid renders into its default 800x600
 * viewport and squeezes forty-six tables into it, so the column names come out as grey smudges.
 * The number is just the width the diagram has always been drawn at.
 * <p>
 * {@code -p puppeteer.json} points the renderer at a browser that is already installed:
 *
 * <pre>
 * {
 *   "executablePath": "C:/Program Files/Google/Chrome/Application/chrome.exe",
 *   "args": ["--no-sandbox", "--disable-dev-shm-usage"]
 * }
 * </pre>
 *
 * Forward slashes, not backslashes - a Windows path with backslashes is not valid JSON, and the
 * error it gives says nothing about which file it was reading. Pointing at the installed Chrome
 * also saves mermaid downloading its own copy, which is some three hundred megabytes.
 *
 * It takes the same DB_URL, DB_USERNAME and DB_PASSWORD the app does, with the same dev defaults.
 */
public class Schema {

    public static void main(String[] args) throws Exception {
        String url = env("DB_URL", "jdbc:mysql://localhost:3306/bbn");
        try (Connection c = DriverManager.getConnection(url, env("DB_USERNAME", "root"),
                env("DB_PASSWORD", "root"))) {

            // relationships: child table -> parent table via one column
            List<String[]> fks = new ArrayList<>();
            Set<String> fkColumns = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("""
                    select table_name, column_name, referenced_table_name
                    from information_schema.key_column_usage
                    where table_schema = database() and referenced_table_name is not null
                    order by table_name, column_name""")) {
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    fks.add(new String[]{rs.getString(1), rs.getString(2), rs.getString(3)});
                    fkColumns.add(rs.getString(1) + "." + rs.getString(2));
                }
            }

            // only single column unique indexes count: a composite one, like
            // (sku_id, pstage_id) on sku_pstage, does not make either column unique on its own
            Set<String> uniques = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("""
                    select table_name, min(column_name)
                    from information_schema.statistics
                    where table_schema = database() and non_unique = 0 and index_name <> 'PRIMARY'
                    group by table_name, index_name having count(*) = 1""")) {
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    uniques.add(rs.getString(1) + "." + rs.getString(2));
                }
            }

            Set<String> primaries = new HashSet<>();
            try (PreparedStatement ps = c.prepareStatement("""
                    select table_name, column_name
                    from information_schema.key_column_usage
                    where table_schema = database() and constraint_name = 'PRIMARY'""")) {
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    primaries.add(rs.getString(1) + "." + rs.getString(2));
                }
            }

            StringBuilder out = new StringBuilder("erDiagram\n");
            for (String[] fk : fks) {
                if (fk[1].equals("created_by_id") || fk[1].equals("last_modified_by_id")) {
                    continue;
                }
                // one of these on the child side for each row of the parent
                String cardinality = uniques.contains(fk[0] + "." + fk[1]) ? "||--o|" : "||--o{";
                out.append("    ").append(fk[2].toUpperCase()).append(" ").append(cardinality).append(" ")
                        .append(fk[0].toUpperCase()).append(" : \"").append(fk[1]).append("\"\n");
            }
            out.append("\n");

            List<String> tables = new ArrayList<>();
            try (PreparedStatement ps = c.prepareStatement("""
                    select table_name from information_schema.tables
                    where table_schema = database() and table_type = 'BASE TABLE' order by table_name""")) {
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    tables.add(rs.getString(1));
                }
            }

            for (String table : tables) {
                out.append("    ").append(table.toUpperCase()).append(" {\n");
                try (PreparedStatement ps = c.prepareStatement("""
                        select column_name, column_type from information_schema.columns
                        where table_schema = database() and table_name = ? order by ordinal_position""")) {
                    ps.setString(1, table);
                    ResultSet rs = ps.executeQuery();
                    while (rs.next()) {
                        String column = rs.getString(1);
                        // mermaid wants one word per type: "bigint unsigned" becomes "bigint",
                        // and the values of an enum, or the precision of a decimal, are dropped -
                        // they are noise next to 19 tables of columns, and an enum's quotes and
                        // commas would break the diagram's syntax outright
                        String type = rs.getString(2).replace(" unsigned", "").replace(" ", "");
                        if (type.startsWith("enum(") || type.startsWith("set(") || type.startsWith("decimal(")) {
                            type = type.substring(0, type.indexOf('('));
                        }
                        String key = primaries.contains(table + "." + column) ? " PK"
                                : fkColumns.contains(table + "." + column) ? " FK"
                                : uniques.contains(table + "." + column) ? " UK" : "";
                        out.append("        ").append(type).append(" ").append(column).append(key).append("\n");
                    }
                }
                out.append("    }\n");
            }
            System.out.print(out);
        }
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
