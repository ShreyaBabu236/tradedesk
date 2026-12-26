package com.tradedesk.web;

import com.tradedesk.repo.CorporateActionRepository;
import com.tradedesk.service.DtoMapper;
import com.tradedesk.service.ReconciliationService;
import com.tradedesk.web.Dtos.*;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;
    private final CorporateActionRepository corporateActionRepository;

    public ReconciliationController(
            ReconciliationService reconciliationService,
            CorporateActionRepository corporateActionRepository
    ) {
        this.reconciliationService = reconciliationService;
        this.corporateActionRepository = corporateActionRepository;
    }

    @GetMapping("/breaks")
    public List<BreakDto> listBreaks(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String breakType
    ) {
        return reconciliationService.listBreaks(status, breakType);
    }

    @PatchMapping("/breaks/{id}")
    public BreakDto updateBreak(@PathVariable Long id, @RequestBody UpdateBreakRequest req) {
        return reconciliationService.updateBreak(id, req);
    }

    @PostMapping(value = "/reconciliation/broker-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ReconciliationResult reconcileBrokerCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate detectedDate
    ) {
        return reconciliationService.reconcileBrokerCsv(file, detectedDate);
    }

    @GetMapping("/corporate-actions")
    public List<CorporateActionDto> listCorporateActions() {
        return corporateActionRepository.findAllByOrderByRecordDateDescIdDesc().stream()
                .map(DtoMapper::toCorporateActionDto)
                .toList();
    }
}
