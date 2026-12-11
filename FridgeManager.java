import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

public class FridgeManager {
    public enum Zone {
        FREEZER("냉동실", 2, 2),
        FRIDGE("냉장실", 3, 2),
        DOOR("도어 포켓", 2, 1);

        private final String label;
        private final int rows;
        private final int cols;

        Zone(String label, int rows, int cols) {
            this.label = label;
            this.rows = rows;
            this.cols = cols;
        }

        public String getLabel() {
            return label;
        }

        public int getRows() {
            return rows;
        }

        public int getCols() {
            return cols;
        }

        public boolean contains(int row, int col) {
            return row >= 0 && row < rows && col >= 0 && col < cols;
        }
    }

    private static class Slot {
        private final List<FoodItem> items = new ArrayList<>();
    }

    // 구역마다 칸 배열을 두고 각 칸의 식재료는 리스트에 보관
    private final HashMap<Zone, Slot[][]> grids = new HashMap<>();

    // 모든 칸의 목록 초기화 후 저장된 좌표에 식재료 복원
    public FridgeManager(List<FoodItem> foods) {
        for (Zone zone : Zone.values()) {
            Slot[][] grid = new Slot[zone.getRows()][zone.getCols()];
            for (int row = 0; row < grid.length; row++) {
                for (int col = 0; col < grid[row].length; col++) {
                    grid[row][col] = new Slot();
                }
            }
            grids.put(zone, grid);
        }

        for (FoodItem food : foods) {
            slot(food.getZone(), food.getRow(), food.getCol()).items.add(food);
        }
    }

    // 화면에서 원본 목록을 수정하지 않도록 목록 복사본 반환
    public List<FoodItem> getItems(Zone zone, int row, int col) {
        return new ArrayList<>(slot(zone, row, col).items);
    }

    public void add(Zone zone, int row, int col, String name, int quantity, LocalDate date, FoodItem.Category category) {
        slot(zone, row, col).items.add(makeFood(zone, row, col, name, quantity, date, category));
    }

    public void update(Zone zone, int row, int col, int index, String name, int quantity, LocalDate date, FoodItem.Category category) {
        itemsAtSelection(zone, row, col, index).set(index, makeFood(zone, row, col, name, quantity, date, category));
    }

    // 입력값 검증 후 분류에 맞는 식재료 객체 생성
    static FoodItem makeFood(Zone zone, int row, int col, String name, int quantity, LocalDate date, FoodItem.Category category) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("식재료 이름을 입력해 주세요.");
        }
        if (name.indexOf('|') >= 0) {
            throw new IllegalArgumentException("식재료 이름에는 |를 넣을 수 없습니다.");
        }
        if (name.indexOf('\n') >= 0 || name.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("식재료 이름에는 Enter를 넣을 수 없습니다.");
        }

        if (quantity < 1) {
            throw new NumberFormatException("수량은 1 이상의 정수로 입력해 주세요.");
        }
        if (date == null || date.getYear() < 1 || date.getYear() > 9999) {
            throw new IllegalArgumentException("유통기한의 년·월·일을 올바르게 입력해 주세요.");
        }

        String trimmedName = name.strip();
        return switch (category) {
            case SENSITIVE -> new SensitiveFood(trimmedName, quantity, date, zone, row, col);
            case GENERAL -> new GeneralFood(trimmedName, quantity, date, zone, row, col);
            case FROZEN -> new FrozenFood(trimmedName, quantity, date, zone, row, col);
        };
    }

    public void remove(Zone zone, int row, int col, int index) {
        itemsAtSelection(zone, row, col, index).remove(index);
    }

    // 이름·유통기한·분류가 같은 항목만 합치고 출발 칸에서 1개 차감
    public void moveOne(Zone from, int fromRow, int fromCol, int index, Zone to, int toRow, int toCol) {
        List<FoodItem> source = itemsAtSelection(from, fromRow, fromCol, index);
        List<FoodItem> target = slot(to, toRow, toCol).items;
        if (source == target) {
            throw new IllegalArgumentException("출발 칸과 다른 칸을 선택해 주세요.");
        }
        FoodItem food = source.get(index);

        // 대상 칸에서 이름·유통기한·분류가 모두 같은 항목 검색
        int match = -1;
        for (int i = 0; i < target.size(); i++) {
            FoodItem other = target.get(i);
            if (other.getCategory() == food.getCategory() && other.getName().equalsIgnoreCase(food.getName())
                    && other.getExpiryDate().equals(food.getExpiryDate())) {
                match = i;
                break;
            }
        }

        if (match < 0) {
            target.add(makeFood(to, toRow, toCol, food.getName(), 1, food.getExpiryDate(), food.getCategory()));
        } else {
            FoodItem other = target.get(match);
            target.set(match, makeFood(to, toRow, toCol, other.getName(), other.getQuantity() + 1,
                    other.getExpiryDate(), other.getCategory()));
        }

        // 대상 칸에 1개 추가 후 출발 칸에서 수량 차감, 수량이 0이면 항목 삭제
        if (food.getQuantity() == 1) {
            source.remove(index);
        } else {
            source.set(index, makeFood(from, fromRow, fromCol, food.getName(), food.getQuantity() - 1,
                    food.getExpiryDate(), food.getCategory()));
        }
    }

    public List<FoodItem> getAll() {
        List<FoodItem> items = new ArrayList<>();
        for (Zone zone : Zone.values()) {
            for (Slot[] row : grids.get(zone)) {
                for (Slot slot : row) {
                    items.addAll(slot.items);
                }
            }
        }
        return items;
    }

    // 칸 안의 보관 순서를 유지하고 유통기한 표시용 목록만 정렬
    public List<FoodItem> getByExpiry() {
        List<FoodItem> items = getAll();
        items.sort(Comparator.comparing(FoodItem::getExpiryDate));
        return items;
    }

    public static String positionOf(Zone zone, int row, int col) {
        return zone.getLabel() + " " + slotName(zone, row, col);
    }

    public static String slotName(Zone zone, int row, int col) {
        String height = row == 0 ? "위" : row == zone.getRows() - 1 ? "아래" : "가운데";
        if (zone.getCols() == 1) {
            return height + " 칸";
        }
        return (col == 0 ? "왼쪽 " : "오른쪽 ") + height + " 칸";
    }

    private List<FoodItem> itemsAtSelection(Zone zone, int row, int col, int index) {
        List<FoodItem> items = slot(zone, row, col).items;
        if (items.isEmpty()) {
            throw new IllegalArgumentException("선택한 칸이 비어 있습니다. 식재료가 있는 칸을 선택해 주세요.");
        }
        if (index < 0 || index >= items.size()) {
            throw new IllegalArgumentException("칸 목록에서 식재료를 선택해 주세요.");
        }
        return items;
    }

    private Slot slot(Zone zone, int row, int col) {
        if (zone == null || !zone.contains(row, col)) {
            throw new IllegalArgumentException("관리할 냉장고 칸을 다시 선택해 주세요.");
        }
        return grids.get(zone)[row][col];
    }
}
