package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.FamilyAccountService;
import com.vitormrock.finagent.domain.SplitMode;
import com.vitormrock.finagent.security.AuthenticatedUserProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

/**
 * Controller REST enxuto para gerenciar a lista dinâmica de moradores da casa e o
 * modo de divisão escolhido ("Caixa Único" vs "Só Contas da Casa").
 */
@RestController
@RequestMapping("/api/family")
@Validated
public class FamilySettingsController {

    public record FamilySettingsResponse(
            String username,
            SplitMode splitMode,
            String splitModeLabel,
            String splitModeDescription,
            List<BudgetResponse.FamilyMemberDto> members
    ) {
        public static FamilySettingsResponse fromDomain(FamilyAccount account) {
            List<BudgetResponse.FamilyMemberDto> memberDtos = account.members().stream()
                    .map(BudgetResponse.FamilyMemberDto::fromDomain)
                    .toList();
            return new FamilySettingsResponse(
                    account.username(),
                    account.splitMode(),
                    account.splitMode().getLabel(),
                    account.splitMode().getDescription(),
                    memberDtos
            );
        }
    }

    public record AddMemberRequest(
            @NotBlank(message = "Informe o nome do morador")
            @Size(max = 100, message = "O nome do morador deve ter no máximo 100 caracteres")
            String name,
            YearMonth yearMonth
    ) {
    }

    public record UpdateSplitModeRequest(
            @NotNull(message = "Escolha um modo de divisão válido (CAIXA_UNICO ou SO_CONTAS_DA_CASA)")
            SplitMode splitMode,
            YearMonth yearMonth
    ) {
    }

    private final FamilyAccountService accountService;
    private final BudgetService budgetService;
    private final AuthenticatedUserProvider userProvider;

    public FamilySettingsController(
            FamilyAccountService accountService,
            BudgetService budgetService,
            AuthenticatedUserProvider userProvider
    ) {
        this.accountService = accountService;
        this.budgetService = budgetService;
        this.userProvider = userProvider;
    }

    @GetMapping
    public FamilySettingsResponse getFamilySettings() {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        return FamilySettingsResponse.fromDomain(account);
    }

    @PostMapping("/members")
    public ResponseEntity<BudgetResponse> addMember(@Valid @RequestBody AddMemberRequest request) {
        FamilyAccount current = userProvider.getAuthenticatedAccount();
        FamilyAccount updated = accountService.addMember(current, request.name());
        YearMonth period = request.yearMonth() != null
                ? request.yearMonth()
                : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
        BudgetOverview overview = budgetService.getBudgetOverview(updated, period);
        return ResponseEntity.status(HttpStatus.CREATED).body(BudgetResponse.fromDomain(overview));
    }

    @DeleteMapping("/members/{memberId}")
    public BudgetResponse removeMember(
            @PathVariable String memberId,
            @RequestParam(name = "yearMonth", required = false) YearMonth yearMonth
    ) {
        FamilyAccount current = userProvider.getAuthenticatedAccount();
        FamilyAccount updated = accountService.removeMember(current, memberId);
        YearMonth period = yearMonth != null ? yearMonth : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
        BudgetOverview overview = budgetService.getBudgetOverview(updated, period);
        return BudgetResponse.fromDomain(overview);
    }

    @PatchMapping("/split-mode")
    public BudgetResponse updateSplitMode(@Valid @RequestBody UpdateSplitModeRequest request) {
        FamilyAccount current = userProvider.getAuthenticatedAccount();
        FamilyAccount updated = accountService.updateSplitMode(current, request.splitMode());
        YearMonth period = request.yearMonth() != null
                ? request.yearMonth()
                : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
        BudgetOverview overview = budgetService.getBudgetOverview(updated, period);
        return BudgetResponse.fromDomain(overview);
    }
}
