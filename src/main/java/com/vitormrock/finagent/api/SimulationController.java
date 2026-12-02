package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.PurchaseSimulationResult;
import com.vitormrock.finagent.domain.SalarySimulationResult;
import com.vitormrock.finagent.security.AuthenticatedUserProvider;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST enxuto para simulações financeiras isoladas por família autenticada.
 */
@RestController
@RequestMapping("/api/simulate")
@Validated
public class SimulationController {

    private final BudgetSimulatorService simulatorService;
    private final AuthenticatedUserProvider userProvider;

    public SimulationController(BudgetSimulatorService simulatorService, AuthenticatedUserProvider userProvider) {
        this.simulatorService = simulatorService;
        this.userProvider = userProvider;
    }

    @PostMapping("/purchase")
    public PurchaseSimulationResponse simulatePurchase(@Valid @RequestBody PurchaseSimulationRequest request) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        PurchaseSimulationResult result = simulatorService.simulatePurchase(
                account.id(),
                request.yearMonth(),
                request.description(),
                request.amount(),
                request.scope()
        );
        return PurchaseSimulationResponse.fromDomain(result);
    }

    @PostMapping("/salary")
    public SalarySimulationResponse simulateSalary(@Valid @RequestBody SalarySimulationRequest request) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        SalarySimulationResult result = simulatorService.simulateSalaryIncrease(
                account.id(),
                request.yearMonth(),
                request.newUserSalary(),
                request.newMotherCashIncome(),
                Boolean.TRUE.equals(request.removeBankDiscount()),
                Boolean.TRUE.equals(request.excludeInstallments())
        );
        return SalarySimulationResponse.fromDomain(result);
    }
}
