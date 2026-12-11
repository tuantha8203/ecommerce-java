package io.github.tuantha8203.ecommerce.app.catalog.internal;

import io.github.tuantha8203.ecommerce.app.catalog.CatalogUnavailableException;
import io.github.tuantha8203.ecommerce.app.catalog.CatalogUnavailableException.Reason;
import io.github.tuantha8203.ecommerce.app.catalog.ProductLookup;
import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

/**
 * P40 Strangler Fig: monolith chỉ đọc sản phẩm qua API của catalog-service.
 * P41: gọi qua HTTP interface CatalogClient (có timeout) và dịch lỗi hạ tầng HTTP thành CatalogUnavailableException,
 * để module gọi không phải biết RestClient, còn client nhận 503 rõ ràng thay vì 500 hoặc treo.
 */
@Component
class HttpProductLookup implements ProductLookup {

    /** Giới hạn mỗi request của catalog-service (ProductSummaryController.MAX_IDS): nhiều hơn thì chia lô. */
    static final int BATCH_SIZE = 100;

    private final CatalogClient catalog;

    HttpProductLookup(CatalogClient catalog) {
        this.catalog = catalog;
    }

    @Override
    public Optional<ProductSummary> findById(Long productId) {
        return Optional.ofNullable(findAllById(List.of(productId)).get(productId));
    }

    @Override
    public Map<Long, ProductSummary> findAllById(Collection<Long> productIds) {
        List<Long> ids = productIds.stream().distinct().toList();
        Map<Long, ProductSummary> found = new HashMap<>();
        for (int from = 0; from < ids.size(); from += BATCH_SIZE) {
            List<Long> batch = ids.subList(from, Math.min(from + BATCH_SIZE, ids.size()));
            List<ProductSummary> summaries = fetch(batch);
            if (summaries != null) {
                summaries.forEach(product -> found.put(product.id(), product));
            }
        }
        return found;
    }

    private List<ProductSummary> fetch(List<Long> batch) {
        try {
            return catalog.summaries(batch);
        } catch (ResourceAccessException ex) {
            // RestClient bọc mọi IOException (timeout, connection refused, reset) vào ResourceAccessException
            throw new CatalogUnavailableException(isTimeout(ex) ? Reason.TIMEOUT : Reason.UNREACHABLE, ex);
        } catch (HttpServerErrorException ex) {
            throw new CatalogUnavailableException(Reason.UPSTREAM_ERROR, ex);
        }
        // 4xx (HttpClientErrorException) cố ý không bắt: đó là bug của monolith (gửi sai request), để thành 500.
    }

    /**
     * JDK HttpClient ném HttpTimeoutException (HttpConnectTimeoutException là lớp con);
     * Apache/Jetty/HttpURLConnection ném SocketTimeoutException. Kiểm cả hai để đổi HTTP client không làm sai reason.
     */
    private static boolean isTimeout(Throwable ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException || cause instanceof SocketTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
