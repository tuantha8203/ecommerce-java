package io.github.tuantha8203.ecommerce.app.shipping;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Shipping", description = "Báo giá vận chuyển")
@RestController
@RequestMapping("/api/v1/shipping")
public class ShippingQuoteController {

    private final ShippingQuoteService service;

    ShippingQuoteController(ShippingQuoteService service) {
        this.service = service;
    }

    @GetMapping("/quotes")
    @Operation(
            summary = "Hỏi phí từ mọi hãng vận chuyển",
            description = "PARALLEL (mặc định): song song trên virtual thread, hãng chậm quá timeout bị bỏ qua. "
                    + "SEQUENTIAL: lần lượt, để so sánh thời gian.")
    public QuoteResult quotes(
            @Parameter(example = "1200") @RequestParam @Min(1) @Max(50_000) int weightGrams,
            @RequestParam(defaultValue = "PARALLEL") QuoteMode mode) {
        return service.quote(new ShipmentRequest(weightGrams), mode);
    }
}
