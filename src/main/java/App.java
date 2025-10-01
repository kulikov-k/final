import org.flywaydb.core.Flyway;
import java.io.InputStream;
import java.sql.*;
import java.util.Properties;

public class App {
    private Connection connection;
    private Properties properties;

    public static void main(String[] args) {
        App app = new App();
        try {
            app.run();
        } catch (Exception e) {
            System.err.println("Ошибка при работе приложения: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public void run() throws Exception {
        // Загрузка конфигурации
        loadProperties();

        // Подключение к БД
        connectToDatabase();

        // Запуск миграций Flyway
        runMigrations();

        // Проверка структуры базы данных
        checkDatabaseStructure();

        // 1. Демонстрация РУЧНЫХ CRUD операций
        demonstrateCRUDOperations();

        // 2. Выполнение запросов из файла test-queries.sql
        executeTestQueries();

        // Закрытие соединения
        closeConnection();
    }

    private void executeTestQueries() {
        System.out.println("\n" + "═".repeat(70));
        System.out.println("=== ВЫПОЛНЕНИЕ ТЕСТОВЫХ ЗАПРОСОВ ИЗ test-queries.sql ===");
        System.out.println("═".repeat(70));

        try {
            // Чтение файла test-queries.sql
            InputStream inputStream = getClass().getClassLoader().getResourceAsStream("test-queries.sql");
            if (inputStream == null) {
                System.err.println("❌ Файл test-queries.sql не найден в resources!");
                return;
            }

            String sqlContent = new String(inputStream.readAllBytes());

            if (sqlContent.isEmpty()) {
                System.err.println("❌ Файл test-queries.sql пустой!");
                return;
            }

            // Разделение запросов
            String[] queries = sqlContent.split(";\\s*");
            int executedQueries = 0;

            for (int i = 0; i < queries.length; i++) {
                String query = queries[i].trim();

                if (query.isEmpty()) {
                    continue;
                }

                // Очистка от комментариев
                String[] lines = query.split("\\r?\\n");
                StringBuilder cleanQuery = new StringBuilder();

                for (String line : lines) {
                    String trimmedLine = line.trim();
                    if (!trimmedLine.isEmpty() && !trimmedLine.startsWith("--")) {
                        cleanQuery.append(trimmedLine).append(" ");
                    }
                }

                String finalQuery = cleanQuery.toString().trim();

                if (finalQuery.isEmpty()) {
                    continue;
                }

                String queryType = finalQuery.split("\\s+")[0].toUpperCase();

                try (Statement stmt = connection.createStatement()) {
                    if (queryType.equals("SELECT")) {
                        ResultSet rs = stmt.executeQuery(finalQuery);
                        printResultSet(rs);
                    } else {
                        int affectedRows = stmt.executeUpdate(finalQuery);
                        System.out.println("✅ " + queryType + " запрос выполнен. Изменено строк: " + affectedRows);
                    }
                    executedQueries++;
                } catch (SQLException e) {
                    System.err.println("❌ Ошибка выполнения запроса: " + e.getMessage());
                }
            }

            System.out.println("\n📊 Выполнено запросов: " + executedQueries);

        } catch (Exception e) {
            System.err.println("❌ Ошибка при выполнении тестовых запросов: " + e.getMessage());
        }
    }
    private void printResultSet(ResultSet rs) throws SQLException {
        ResultSetMetaData metaData = rs.getMetaData();
        int columnCount = metaData.getColumnCount();

        // Определяем ширину колонок
        int[] columnWidths = new int[columnCount];
        String[] columnNames = new String[columnCount];

        for (int i = 1; i <= columnCount; i++) {
            columnNames[i-1] = metaData.getColumnName(i);
            columnWidths[i-1] = Math.max(columnNames[i-1].length(), 15); // минимальная ширина 15
        }

        // Создаем верхнюю границу таблицы
        printTableLine(columnWidths, "top");

        // Заголовки таблицы
        System.out.print("│");
        for (int i = 0; i < columnCount; i++) {
            System.out.printf(" %-" + (columnWidths[i] - 1) + "s│", truncateString(columnNames[i], columnWidths[i] - 1));
        }
        System.out.println();

        // Разделитель заголовков
        printTableLine(columnWidths, "middle");

        // Данные таблицы
        int rowCount = 0;
        while (rs.next() && rowCount < 20) { // Ограничиваем вывод 20 строками
            System.out.print("│");
            for (int i = 1; i <= columnCount; i++) {
                String value = rs.getString(i) != null ? rs.getString(i) : "NULL";
                System.out.printf(" %-" + (columnWidths[i-1] - 1) + "s│",
                        truncateString(value, columnWidths[i-1] - 1));
            }
            System.out.println();
            rowCount++;
        }

        // Нижняя граница таблицы
        printTableLine(columnWidths, "bottom");

        if (rowCount == 20) {
            System.out.println("⚠️  Вывод ограничен 20 строками");
        } else {
            System.out.println("📊 Всего строк: " + rowCount);
        }
    }

    private void printTableLine(int[] widths, String type) {
        char left, middle, right;

        switch (type) {
            case "top":
                left = '┌';
                middle = '┬';
                right = '┐';
                break;
            case "middle":
                left = '├';
                middle = '┼';
                right = '┤';
                break;
            case "bottom":
                left = '└';
                middle = '┴';
                right = '┘';
                break;
            default:
                left = '├';
                middle = '┼';
                right = '┤';
        }

        System.out.print(left);
        for (int i = 0; i < widths.length; i++) {
            for (int j = 0; j < widths[i]; j++) {
                System.out.print("─");
            }
            if (i < widths.length - 1) {
                System.out.print(middle);
            }
        }
        System.out.println(right);
    }

    private void loadProperties() throws Exception {
        properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("application.properties")) {
            if (input == null) {
                throw new RuntimeException("Не найден файл application.properties");
            }
            properties.load(input);
        }
    }

    private void connectToDatabase() throws Exception {
        String url = properties.getProperty("db.url");
        String username = properties.getProperty("db.username");
        String password = properties.getProperty("db.password");

        Class.forName(properties.getProperty("db.driver"));
        connection = DriverManager.getConnection(url, username, password);
        connection.setAutoCommit(false);

        System.out.println("✅ Успешное подключение к базе данных PostgreSQL");
    }

    private void runMigrations() {
        String url = properties.getProperty("db.url");
        String username = properties.getProperty("db.username");
        String password = properties.getProperty("db.password");

        Flyway flyway = Flyway.configure()
                .dataSource(url, username, password)
                .locations(properties.getProperty("flyway.locations"))
                .load();

        System.out.println("🔄 Запуск миграций базы данных...");
        flyway.migrate();
        System.out.println("✅ Миграции базы данных успешно выполнены");
    }

    private void checkDatabaseStructure() throws SQLException {
        System.out.println("\n--- ПРОВЕРКА СТРУКТУРЫ БАЗЫ ДАННЫХ ---");

        DatabaseMetaData metaData = connection.getMetaData();

        // Проверяем существование таблиц
        String[] tableTypes = {"TABLE"};
        ResultSet tables = metaData.getTables(null, null, "%", tableTypes);

        System.out.println("Найдены таблицы:");
        while (tables.next()) {
            String tableName = tables.getString("TABLE_NAME");
            System.out.println("✅ " + tableName);
        }

        // Проверяем данные в таблицах
        checkTableData("product");
        checkTableData("customer");
        checkTableData("order_status");
        checkTableData("orders");
    }

    private void checkTableData(String tableName) throws SQLException {
        String sql = "SELECT COUNT(*) as count FROM " + tableName;
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                int count = rs.getInt("count");
                System.out.println("📊 Таблица " + tableName + ": " + count + " записей");
            }
        }
    }

    private void demonstrateCRUDOperations() {
        try {
            System.out.println("\n" + "═".repeat(70));
            System.out.println("=== ДЕМОНСТРАЦИЯ РУЧНЫХ CRUD ОПЕРАЦИЙ ===");
            System.out.println("═".repeat(70));

            // 1. Вставка нового товара и покупателя
            demonstrateInsertOperations();

            // 2. Создание заказа для покупателя
            demonstrateOrderCreation();

            // 3. Чтение последних 5 заказов
            demonstrateReadOperations();

            // 4. Обновление цены товара и количества на складе
            demonstrateUpdateOperations();

            // 5. Удаление тестовых записей
            demonstrateDeleteOperations();

            // Коммит транзакции
            connection.commit();
            System.out.println("\n✅ Все ручные CRUD операции успешно выполнены");

        } catch (Exception e) {
            try {
                connection.rollback();
                System.err.println("❌ Ошибка при выполнении операций. Транзакция откачена: " + e.getMessage());
                e.printStackTrace();
            } catch (SQLException ex) {
                System.err.println("❌ Ошибка при откате транзакции: " + ex.getMessage());
            }
        }
    }

    private void demonstrateInsertOperations() throws SQLException {
        System.out.println("\n--- 1. ВСТАВКА НОВЫХ ДАННЫХ ---");

        // Вставка нового товара
        String insertProductSQL = "INSERT INTO product (description, price, quantity, category) VALUES (?, ?, ?, ?)";
        try (PreparedStatement pstmt = connection.prepareStatement(insertProductSQL, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, "Игровая консоль PlayStation 5");
            pstmt.setDouble(2, 55000.00);
            pstmt.setInt(3, 15);
            pstmt.setString(4, "Электроника");
            pstmt.executeUpdate();

            try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    int productId = generatedKeys.getInt(1);
                    System.out.println("✅ Добавлен новый товар с ID: " + productId);
                }
            }
        }

        // Вставка нового покупателя
        String insertCustomerSQL = "INSERT INTO customer (first_name, last_name, phone, email) VALUES (?, ?, ?, ?)";
        try (PreparedStatement pstmt = connection.prepareStatement(insertCustomerSQL, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, "Сергей");
            pstmt.setString(2, "Васильев");
            pstmt.setString(3, "+79161112233");
            pstmt.setString(4, "sergey.vasiliev@mail.com");
            pstmt.executeUpdate();

            try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    int customerId = generatedKeys.getInt(1);
                    System.out.println("✅ Добавлен новый покупатель с ID: " + customerId);
                }
            }
        }
    }

    private void demonstrateOrderCreation() throws SQLException {
        System.out.println("\n--- 2. СОЗДАНИЕ ЗАКАЗА ---");

        // Создание заказа
        String insertOrderSQL = "INSERT INTO orders (product_id, customer_id, quantity, status_id) VALUES (?, ?, ?, ?)";
        try (PreparedStatement pstmt = connection.prepareStatement(insertOrderSQL, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setInt(1, 1); // product_id
            pstmt.setInt(2, 1); // customer_id
            pstmt.setInt(3, 2); // quantity
            pstmt.setInt(4, 1); // status_id (Новый)

            int affectedRows = pstmt.executeUpdate();
            if (affectedRows > 0) {
                try (ResultSet generatedKeys = pstmt.getGeneratedKeys()) {
                    if (generatedKeys.next()) {
                        int orderId = generatedKeys.getInt(1);
                        System.out.println("✅ Создан новый заказ с ID: " + orderId);
                        System.out.println("   Товар ID: 1, Покупатель ID: 1, Количество: 2, Статус: Новый");
                    }
                }
            }
        }
    }

    private void demonstrateReadOperations() throws SQLException {
        System.out.println("\n--- 3. ЧТЕНИЕ ПОСЛЕДНИХ 5 ЗАКАЗОВ ---");

        String selectOrdersSQL = """
            SELECT 
                o.id as order_id,
                o.date_order,
                o.quantity as order_quantity,
                c.first_name || ' ' || c.last_name as customer_name,
                c.email as customer_email,
                p.description as product_description,
                p.price as product_price,
                os.name as status_name
            FROM orders o
            JOIN customer c ON o.customer_id = c.id
            JOIN product p ON o.product_id = p.id
            JOIN order_status os ON o.status_id = os.id
            ORDER BY o.date_order DESC
            LIMIT 5
            """;

        try (PreparedStatement pstmt = connection.prepareStatement(selectOrdersSQL);
             ResultSet rs = pstmt.executeQuery()) {

            if (!rs.isBeforeFirst()) {
                System.out.println("⚠️  Заказы не найдены");
                return;
            }

            printResultSet(rs);
        }
    }

    private void demonstrateUpdateOperations() throws SQLException {
        System.out.println("\n--- 4. ОБНОВЛЕНИЕ ДАННЫХ ---");

        // Покажем текущие данные первого товара
        showProductInfo(1);

        // Обновление цены товара и количества на складе
        String updateProductSQL = "UPDATE product SET price = ?, quantity = ? WHERE id = ?";
        try (PreparedStatement pstmt = connection.prepareStatement(updateProductSQL)) {
            pstmt.setDouble(1, 48000.00); // Новая цена
            pstmt.setInt(2, 12); // Новое количество
            pstmt.setInt(3, 1); // ID товара

            int affectedRows = pstmt.executeUpdate();
            if (affectedRows > 0) {
                System.out.println("✅ Данные товара обновлены:");
                System.out.println("   - Новая цена: 48000.00");
                System.out.println("   - Новое количество: 12");
            }
        }

        // Покажем обновленные данные
        showProductInfo(1);
    }

    private void demonstrateDeleteOperations() throws SQLException {
        System.out.println("\n--- 5. УДАЛЕНИЕ ТЕСТОВЫХ ЗАПИСЕЙ ---");

        // Удаление тестового заказа (последний созданный)
        String deleteOrderSQL = "DELETE FROM orders WHERE id = (SELECT MAX(id) FROM orders)";
        try (PreparedStatement pstmt = connection.prepareStatement(deleteOrderSQL)) {
            int affectedRows = pstmt.executeUpdate();
            if (affectedRows > 0) {
                System.out.println("✅ Удален последний тестовый заказ");
            }
        }

        // Удаление тестового покупателя
        String deleteCustomerSQL = "DELETE FROM customer WHERE email = ?";
        try (PreparedStatement pstmt = connection.prepareStatement(deleteCustomerSQL)) {
            pstmt.setString(1, "sergey.vasiliev@mail.com");
            int affectedRows = pstmt.executeUpdate();
            if (affectedRows > 0) {
                System.out.println("✅ Удален тестовый покупатель: sergey.vasiliev@mail.com");
            }
        }

        // Удаление тестового товара
        String deleteProductSQL = "DELETE FROM product WHERE description = ?";
        try (PreparedStatement pstmt = connection.prepareStatement(deleteProductSQL)) {
            pstmt.setString(1, "Игровая консоль PlayStation 5");
            int affectedRows = pstmt.executeUpdate();
            if (affectedRows > 0) {
                System.out.println("✅ Удален тестовый товар: Игровая консоль PlayStation 5");
            }
        }
    }

    private void showProductInfo(int productId) throws SQLException {
        String sql = "SELECT description, price, quantity FROM product WHERE id = ?";
        try (PreparedStatement pstmt = connection.prepareStatement(sql)) {
            pstmt.setInt(1, productId);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                System.out.println("   Текущие данные товара '" + rs.getString("description") + "':");
                System.out.println("   - Цена: " + rs.getDouble("price"));
                System.out.println("   - Количество на складе: " + rs.getInt("quantity"));
            }
        }
    }

    private String truncateString(String str, int length) {
        if (str != null && str.length() > length) {
            return str.substring(0, length - 3) + "...";
        }
        return str;
    }

    private void closeConnection() {
        if (connection != null) {
            try {
                connection.close();
                System.out.println("\n✅ Соединение с базой данных закрыто");
            } catch (SQLException e) {
                System.err.println("❌ Ошибка при закрытии соединения: " + e.getMessage());
            }
        }
    }
}