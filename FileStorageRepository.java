import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;


public class FileStorageRepository implements StorageRepository {
    private final Path foodFile;


    public FileStorageRepository(Path directory) {
        foodFile = directory.resolve("fridge-data.txt");

    }


    @Override
    public List<FoodItem> loadFoods() throws IOException {
        List<FoodItem> foods = new ArrayList<>();


        if (Files.notExists(foodFile)) {
            return foods;
        }


        // 저장 순서 구역, 행, 열, 이름, 수량, 유통기한, 분류
        for (String line : Files.readAllLines(foodFile, StandardCharsets.UTF_8)) {
            // 열 개수를 정확히 검사할 수 있도록 마지막 열의 빈 값도 유지
            String[] fields = line.split("\\|", -1);


            if (fields.length != 7) continue;


            try {
                FridgeManager.Zone zone = FridgeManager.Zone.valueOf(fields[0]);
                int row = Integer.parseInt(fields[1]), col = Integer.parseInt(fields[2]);
                int quantity = Integer.parseInt(fields[4]);
                LocalDate date = LocalDate.parse(fields[5]);


                if (zone.contains(row, col)) {
                    FoodItem.Category category = FoodItem.Category.valueOf(fields[6]);
                    foods.add(FridgeManager.makeFood(zone, row, col, fields[3], quantity, date, category));
                }
            } catch (IllegalArgumentException | DateTimeParseException ignored) {
                // 구역·수량·날짜 등을 읽는 중 예외가 발생한 줄만 제외
            }
        }


        return foods;

    }


    @Override
    public void save(List<FoodItem> foods) throws IOException {
        List<String> lines = new ArrayList<>();

        for (FoodItem food : foods) {
            lines.add(food.getZone().name() + "|" + food.getRow() + "|"
                    + food.getCol() + "|" + food.getName() + "|" + food.getQuantity() + "|" + food.getExpiryDate()
                    + "|" + food.getCategory().name());
        }

        // 마지막 식재료를 삭제한 경우에도 빈 목록으로 저장
        Files.write(foodFile, lines, StandardCharsets.UTF_8);

    }
}
