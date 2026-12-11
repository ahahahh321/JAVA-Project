import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// 칸 이동 후에도 분류가 유지되도록 보관 위치와 식재료 분류를 별도 저장
public abstract class FoodItem {
    public enum Category {
        SENSITIVE("유통기한 주의 식품"),
        GENERAL("일반 식품"),
        FROZEN("냉동식품");

        private final String label;

        Category(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final Category category;
    private final String name;
    private final int quantity;
    private final LocalDate expiryDate;

    private final FridgeManager.Zone zone;
    private final int row;
    private final int col;

    protected FoodItem(Category category, String name, int quantity, LocalDate expiryDate,
                       FridgeManager.Zone zone, int row, int col) {
        this.category = category;
        this.name = name;
        this.quantity = quantity;
        this.expiryDate = expiryDate;
        this.zone = zone;
        this.row = row;
        this.col = col;
    }

    public Category getCategory() {
        return category;
    }

    // 하위 클래스가 정하는 노란색 표시 시작 기준
    public abstract int getWarningDays();

    public String getName() {
        return name;
    }

    public int getQuantity() {
        return quantity;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public FridgeManager.Zone getZone() {
        return zone;
    }

    public int getRow() {
        return row;
    }

    public int getCol() {
        return col;
    }

    public long getDaysUntilExpiry(LocalDate today) {
        return ChronoUnit.DAYS.between(today, expiryDate);
    }

    // 남은 날짜는 D-숫자, 당일은 D-Day, 지난 날짜는 D+숫자로 표시
    public String getDDay(LocalDate today) {
        long days = getDaysUntilExpiry(today);
        if (days == 0) {
            return "D-Day";
        }
        return days > 0 ? "D-" + days : "D+" + (-days);
    }

    // 분류별 기준일부터 만료일 전날까지 노란색 표시 대상
    public boolean isDueSoon(LocalDate today) {
        long days = getDaysUntilExpiry(today);
        return days > 0 && days <= getWarningDays();
    }
}
