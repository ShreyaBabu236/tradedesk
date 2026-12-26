package com.tradedesk.web;

import com.tradedesk.service.CorporateActionService;
import com.tradedesk.web.Dtos.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/corporate-actions")
public class CorporateActionController {

    private final CorporateActionService corporateActionService;

    public CorporateActionController(CorporateActionService corporateActionService) {
        this.corporateActionService = corporateActionService;
    }

    @GetMapping
    public List<CorporateActionDto> listActions() {
        return corporateActionService.listActions();
    }

    @GetMapping("/{id}")
    public CorporateActionDto getAction(@PathVariable Long id) {
        return corporateActionService.getAction(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CorporateActionDto createAction(@RequestBody CreateCorporateActionRequest req) {
        return corporateActionService.createAction(req);
    }

    @GetMapping("/{id}/applications")
    public List<CorporateActionApplicationDto> listApplications(@PathVariable Long id) {
        return corporateActionService.listApplications(id);
    }

    @GetMapping("/{id}/preview")
    public CorporateActionPreviewDto preview(
            @PathVariable Long id,
            @RequestParam(required = false) BigDecimal cashInLieuPrice
    ) {
        return corporateActionService.preview(id, cashInLieuPrice);
    }

    @PostMapping("/{id}/apply")
    public CorporateActionApplyResultDto apply(
            @PathVariable Long id,
            @RequestBody(required = false) ApplyCorporateActionRequest req
    ) {
        return corporateActionService.apply(id, req);
    }

    @GetMapping("/{id}/reverse-preview")
    public CorporateActionReversePreviewDto previewReverse(@PathVariable Long id) {
        return corporateActionService.previewReverse(id);
    }

    @PostMapping("/{id}/reverse")
    public CorporateActionApplyResultDto reverse(@PathVariable Long id) {
        return corporateActionService.reverse(id);
    }
}
