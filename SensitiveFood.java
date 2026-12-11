import java.time.LocalDate;

public class SensitiveFood extends FoodItem {
    public SensitiveFood(String name, int quantity, LocalDate expiryDate, FridgeManager.Zone zone, int row, int col) {
        super(Category.SENSITIVE, name, quantity, expiryDate, zone, row, col);
    }

    // 유통기한 주의 식품의 임박 기준 D-5
    @Override
    public int getWarningDays() {
        return 5;
    }
}
