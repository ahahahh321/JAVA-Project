import java.io.IOException;
import java.util.List;

// 저장소가 제공할 저장·불러오기 메서드 선언
// Main에서 파일 처리의 세부 구현과 분리해 저장을 요청하기 위한 인터페이스
public interface StorageRepository {
    List<FoodItem> loadFoods() throws IOException;

    void save(List<FoodItem> foods) throws IOException;
}
