import java.time.LocalDate;

public class GeneralFood extends FoodItem {
    public GeneralFood(String name, int quantity, LocalDate expiryDate, FridgeManager.Zone zone, int row, int col) {
        super(Category.GENERAL, name, quantity, expiryDate, zone, row, col);
    }

    // 일반 식품의 임박 기준 D-3
    @Override
    public int getWarningDays() {
        return 3;
    }
}
