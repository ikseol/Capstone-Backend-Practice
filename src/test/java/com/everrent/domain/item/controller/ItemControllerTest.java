package com.everrent.domain.item.controller;

import com.everrent.domain.category.entity.Category;
import com.everrent.domain.category.repository.CategoryRepository;
import com.everrent.domain.item.dto.ItemCreateRequest;
import com.everrent.domain.item.entity.Item;
import com.everrent.domain.item.repository.ItemRepository;
import com.everrent.domain.user.entity.User;
import com.everrent.domain.user.repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.aspectj.lang.annotation.Before;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.View;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@SpringBootTest
class ItemControllerTest {

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private View error;


    // 물품 엔티티에 카테고리와 소유자를 Not Null로 지정했기 때문에 물품 등록시에 소유자와 카테고리가 필수값임.
    // 각각의 테스트 전에 카테고리와 소유자를 설정하고, 물품을 저장할 때 활용하기 위해 BeforeEach로 DB에 미리 유저 정보과 카테고리 정보를 저장
    Category testCategory;
    User testOwner;


    @BeforeEach
    void setUp() {
        testCategory = categoryRepository.save(Category.builder()
                .name("테스트 카테고리")
                .build());

        testOwner = userRepository.save(User.builder()
                .username("1")
                .password("1234")
                .nickname("테스트 닉네임")
                .phone("010-0000-0000")
                .build());
    }

    // 각각 테스트 메소드 실행 후 DB에 저장된 정보를 정리하기 위한 메소드
    @AfterEach
    void cleanUp() {
        itemRepository.deleteAll();
        userRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    // 모든 테스트 클래스 종료시 마지막으로 실행될 메서드, After/BeforeAll 은 static 메소드여야함.
    @AfterAll
    static void testEnd() {
        // 테스트용으로 println만 실행
        System.out.println("모든 테스트가 종료되었습니다.");
    }

    @Test
    @DisplayName("물품 등록 테스트")
    void item() throws Exception {
        // given: 등록할 물품 요청 데이터 준비
        // 추후 값 검증을 위해 변수에 담아서 저장
        String title = "테스트 물품";
        String description = "테스트 설명";
        Integer pricePerDay = 10000;
        Category category = testCategory;
        Long ownerId = testOwner.getId();

        // 아이템 생성 요청 DTO에 정보를 저장
        ItemCreateRequest item = new ItemCreateRequest(title, description, pricePerDay, category.getId());

        // objectMapper를 활용해 아이템 생성 요청 DTO를 JSON으로 변환
        String itemJSON = objectMapper.writeValueAsString(item);

        // when : POST 요청 전송으로 물품 등록 요청 보냄, 검증을 위해 result에 저장
        ResultActions result = mockMvc.perform(post("/api/items")
                        .header("X-User-Id", ownerId)
                        // 아직 로그인 기능이 없기 때문에 유저 ID는 HTTP요청 헤더의 X-User-Id로 받음.
                        .contentType(MediaType.APPLICATION_JSON).content(itemJSON));
                        // contentType = HTTP요청 BODY는 JSON 이라는 의미  content = JSON자체를 의미

        // then : 응답 상태 및 본문 검증
        // HTTP 상태 코드가 201인지 검증
        result.andExpect(status().isCreated());

        // 물품 전체 조회 결과를 저장
        List<Item> itemList = itemRepository.findAll();
        // 아이템 전체 조회 결과가 1개인가? == 아무것도 없는 DB에 물품 하나만 등록했기 때문에
        assertThat(itemList.size()).isEqualTo(1);

        Item savedItem = itemList.get(0);  // 위에서  findAll 해서 가져온 리스트의 첫 번째 물품을 따로 저장

        // DB에 실제로 저장된 제목, 설명, 일일대여료, 카테고리와
        // 위의 변수에 저장한 제목, 설명, 일일대여료, 카테고리가 서로 같은지 검증
        assertThat(savedItem.getTitle()).isEqualTo(title);
        assertThat(savedItem.getDescription()).isEqualTo(description);
        assertThat(savedItem.getPricePerDay()).isEqualTo(pricePerDay);
        assertThat(savedItem.getCategory().getId()).isEqualTo(category.getId());

        // 추가로 mockMvc요청에서 준 테스트 유저의 ID와 등록된 물품의 소유자가 같은지도 검증
        assertThat(savedItem.getOwner().getId()).isEqualTo(ownerId);

    }

    @Test
    @DisplayName("입력값 검증 테스트")
    void validTest() throws Exception {
        // given: 필수 항목 누락 또는 형식 오류가 있는 요청 데이터 준비
        // 추후 값 검증을 위해 변수에 담아서 저장
        String title = " "; // 제목을 일부러 빈 문자열로 저장.
        String description = "값 검증 테스트 설명";
        Integer pricePerDay = 80000;
        Category category = testCategory;
        Long ownerId = testOwner.getId();

        // 제목이 빈 문자열인 아이템 생성 요청 DTO 생성
        ItemCreateRequest item = new ItemCreateRequest(title, description, pricePerDay, category.getId());

        // objectMapper를 활용해 아이템 생성 요청 DTO를 JSON으로 변환
        String itemJSON = objectMapper.writeValueAsString(item);

        // when : 물품 등록 요청을 보냄.
        ResultActions result = mockMvc.perform(post("/api/items")
                .header("X-User-Id", ownerId)
                // 아직 로그인 기능이 없기 때문에 유저 ID는 HTTP요청 헤더의 X-User-Id로 받음.
                //  값은 테스트 유저의 id
                .contentType(MediaType.APPLICATION_JSON).content(itemJSON));
                // contentType = HTTP요청 BODY는 JSON 이라는 의미  content = JSON자체를 의미

        // then : 검증 실패 응답(예: 400 Bad Request) 및 DB 등록 여부 확인

        // HTTP 상태 코드가 400 Bad Request 인지 검증
        result.andExpect(status().isBadRequest());

        // DB 등록 여부 확인  ( isEmpty() = 비어있으면 true를 출력함 잘못된 값이 저장되지 않아야 정상 )
        assertThat(itemRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("물품 상세 조회 테스트")
    void itemDetail() throws Exception {
        // given: 조회 대상 물품 데이터 준비
        // 추후 값 검증을 위해 저장할 정보들을 변수에 담아서 저장
        String title = "상세조회 테스트 물품";
        String description = "상세조회 테스트 설명";
        Integer pricePerDay = 20000;
        Boolean isAvailable = true;
        User owner = testOwner;
        Category category = testCategory;

        Item item = new Item(title, description, pricePerDay, isAvailable, owner, category);

        // DB에 저장 + 저장된 물품의 ID를 알아내기 위해 변수에 저장
        Item savedItem = itemRepository.save(item);
        // 저장된 물품의 ID를 추출해와 변수에 저장
        Long id = savedItem.getId();

        // when : GET 요청 전송해 특정 물품의 상세 정보를 전달받음
        // /api/items/{id} URL에 get 요청을 전송하고 그 요청의 결과 result 변수에 저장
        ResultActions result = mockMvc.perform(get("/api/items/" + id));

        // then: 상세 정보 응답 검증
        // 상태 코드가 200 ok가 맞는지 검증
        result.andExpect(status().isOk());

        // 응답에 있는 제목, 설명, 일일대여료, 대여가능여부, 소유자id, 소유자이름, 카테고리id, 카테고리이름이
        // 위의 변수에 저장한 값과 동일한지 검증
        result.andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.description").value(description))
                .andExpect(jsonPath("$.pricePerDay").value(pricePerDay))
                .andExpect(jsonPath("$.isAvailable").value(isAvailable))
                .andExpect(jsonPath("$.ownerId").value(owner.getId()))
                .andExpect(jsonPath("$.ownerNickname").value(owner.getNickname()))
                .andExpect(jsonPath("$.categoryId").value(category.getId()))
                .andExpect(jsonPath("$.categoryName").value(category.getName()));
    }


// 사용 안하는 테스트코드를 임시로 주석처리함.
//    @Test
//    @DisplayName("CRUD 테스트 - 전체 물품 조회")
//    @Transactional
//    void findAllItems() throws Exception {
//        // 1. Given 준비
//        Item item = Item.builder()
//                .title("캠핑 텐트")
//                .pricePerDay(50000)
//                .description("상태 좋은 텐트 대여합니다.")
//                .owner(testOwner)
//                .category(testCategory)
//                .build();
//
//        Item item2 = Item.builder()
//                .title("가스 버너")
//                .pricePerDay(20000)
//                .description("상태 좋은 가스 버너 대여합니다.")
//                .owner(testOwner)
//                .category(testCategory)
//                .build();
//
//        Item savedItem = itemRepository.save(item);
//        Item savedItem2 = itemRepository.save(item2);
//
//        // 2. When 실행
//        ResultActions result = mockMvc.perform(get("/api/items"));
//
//        // 3. then 검증
//        result.andExpect(status().isOk())
//                .andExpect(jsonPath("$.length()").value(2))
//                .andExpect(jsonPath("$[*].title").value(
//                        org.hamcrest.Matchers.containsInAnyOrder("캠핑 텐트", "가스 버너")
//                ));
//    }
//
//
//    @Test
//    @DisplayName("더티 체킹(변경 감지) 테스트")
//    @Transactional
//        // 테스트 메서드 내에서 트랜잭션을 유지해 줌
//    void dirtyCheckingTest() {
//        // 1. Given: 테스트용 물품을 DB에 저장
//        Item item = Item.builder()
//                .title("캠핑 텐트")
//                .pricePerDay(50000)
//                .description("상태 좋은 텐트 대여합니다.")
//                .build();
//        Item savedItem = itemRepository.save(item);
//
//        // 테스트용 카테고리 정보를 생성, 저장
//        Category category = Category.builder()
//                .name("캠핑장비카테고리")
//                .build();
//        Category savedCategory = categoryRepository.save(category);
//
//        // 2. When: ID로 엔티티를 조회한 후, setter나 변경 메서드로 값만 수정
//        // (주의: itemRepository.save()를 호출하지 않습니다!)
//        Item findItem = itemRepository.findById(savedItem.getId()).orElseThrow();
//
//        // 엔티티 내부의 값 변경 (예시 메서드 또는 setter)
//        findItem.update("감성 캠핑 텐트(수정)", "셜명 수정", 3000, savedCategory);
//
//        // 트랜잭션 커밋 시점에 쿼리가 나가도록 강제로 flush 호출 (콘솔 로그 확인용)
//        itemRepository.flush();
//
//        // 3. Then: 값이 정상적으로 변경되었는지 단언(Assertion)
//        Item updatedItem = itemRepository.findById(savedItem.getId()).orElseThrow();
//        assertThat(updatedItem.getTitle()).isEqualTo("감성 캠핑 텐트(수정)");
//        assertThat(updatedItem.getPricePerDay()).isEqualTo(60000);
//    }

}