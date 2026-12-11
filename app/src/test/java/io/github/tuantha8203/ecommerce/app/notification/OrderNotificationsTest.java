package io.github.tuantha8203.ecommerce.app.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import io.github.tuantha8203.ecommerce.app.order.event.OrderCreated;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

/**
 * DoD P31: commit xong mới gửi; rollback thì không gửi.
 * "Email" ở profile mặc định là dòng log "[CONSOLE] Gửi tới …" của ConsoleNotificationSender: OutputCaptureExtension bắt lại.
 *
 * @RecordApplicationEvents: thấy được sự kiện ĐÃ PHÁT, kể cả khi listener không chạy.
 */
@IntegrationTest
@RecordApplicationEvents
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Thông báo theo sự kiện đơn hàng (sau commit)")
class OrderNotificationsTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ApplicationEventPublisher publisher;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    ApplicationEvents events;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    JdbcClient jdbc;

    String email;
    Long productId; // không quản lý kho

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        email = "notify-" + suffix + "@example.com";
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "NTF-" + suffix.toUpperCase(),
                        "Hang notify",
                        null,
                        new BigDecimal("100000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from payments where order_id in (select id from orders where customer_email = :email)")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_items where product_id = :id")
                .param("id", productId)
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", email)
                .update();
        products.deleteById(productId);
    }

    @Test
    @DisplayName("sự kiện phát trong transaction đã COMMIT → gửi email")
    void committedEventSendsEmail(CapturedOutput output) {
        new TransactionTemplate(transactionManager)
                .executeWithoutResult(status -> publisher.publishEvent(created(900_001L)));

        assertThat(output.getOut()).contains("Gửi tới " + email + ": Đơn hàng #900001 đã được đặt");
    }

    @Test
    @DisplayName("sự kiện phát trong transaction bị ROLLBACK → đã phát nhưng KHÔNG gửi")
    void rolledBackEventSendsNothing(CapturedOutput output) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            publisher.publishEvent(created(900_002L));
            status.setRollbackOnly();
        });

        assertThat(events.stream(OrderCreated.class)).hasSize(1); // sự kiện CÓ được phát…
        assertThat(output.getOut()).doesNotContain("#900002"); // …nhưng không ai nhận
    }

    @Test
    @DisplayName("sự kiện phát KHÔNG có transaction → bị bỏ âm thầm (fallbackExecution = false)")
    void eventWithoutTransactionIsDropped(CapturedOutput output) {
        publisher.publishEvent(created(900_003L));

        assertThat(output.getOut()).doesNotContain("#900003");
    }

    @Test
    @DisplayName("đặt hàng qua API: phát đúng 1 OrderCreated và khách nhận email")
    void placingAnOrderEmailsTheCustomer(CapturedOutput output) throws Exception {
        Long id = createOrder(null);

        assertThat(events.stream(OrderCreated.class))
                .singleElement()
                .extracting(OrderCreated::orderId)
                .isEqualTo(id);
        assertThat(output.getOut()).contains("Gửi tới " + email + ": Đơn hàng #" + id + " đã được đặt");
    }

    @Test
    @DisplayName("5 request cùng Idempotency-Key cùng lúc: 1 đơn, đúng 1 email (các lần thử bị rollback không gửi)")
    void concurrentDuplicatesSendOneEmail(CapturedOutput output) throws Exception {
        String key = UUID.randomUUID().toString();
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Long>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(5)) {
            for (int i = 0; i < 5; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return createOrder(key);
                }));
            }
            start.countDown();
        }

        Set<Long> ids = new HashSet<>();
        for (Future<Long> result : results) {
            ids.add(result.get());
        }
        assertThat(ids).hasSize(1);
        Long id = ids.iterator().next();
        // Đếm MỌI email gửi tới khách: với @EventListener, các lần thử bị rollback cũng gửi, kèm id của đơn KHÔNG tồn
        // tại
        assertThat(StringUtils.countOccurrencesOf(output.getOut(), "Gửi tới " + email + ": Đơn hàng #"))
                .isEqualTo(1);
        assertThat(output.getOut()).contains("Gửi tới " + email + ": Đơn hàng #" + id + " đã được đặt");
    }

    @Test
    @DisplayName("thanh toán rồi huỷ: mỗi bước một email")
    void payAndCancelSendEmails(CapturedOutput output) throws Exception {
        Long id = createOrder(null);

        mockMvc.perform(post("/api/v1/orders/{id}/payments", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"method\":\"COD\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/orders/{id}/cancel", id)).andExpect(status().isOk());

        assertThat(output.getOut())
                .contains("Đơn hàng #" + id + " đã được thanh toán (COD)")
                .contains("Đơn hàng #" + id + " đã bị huỷ");
    }

    private OrderCreated created(Long orderId) {
        return new OrderCreated(orderId, email, new BigDecimal("100000"), "VND", Instant.now());
    }

    private Long createOrder(String idempotencyKey) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerEmail\":\"%s\",\"items\":[{\"productId\":%d,\"quantity\":1}]}"
                        .formatted(email, productId));
        if (idempotencyKey != null) {
            request.header("Idempotency-Key", idempotencyKey);
        }
        String body = mockMvc.perform(request)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
