import java.time.LocalDate;

public class FrozenFood extends FoodItem {
    public FrozenFood(String name, int quantity, LocalDate expiryDate, FridgeManager.Zone zone, int row, int col) {
        super(Category.FROZEN, name, quantity, expiryDate, zone, row, col);
    }

    // 냉동식품의 임박 기준 D-7
    @Override
    public int getWarningDays() {
        return 7;
    }
}
