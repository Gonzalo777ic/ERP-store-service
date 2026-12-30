package com.valeerp.treasury;

import java.time.Instant;

public record CashSessionResponse(
        Long id,
        Long cashRegisterId,
        String status,
        Instant openedAt,
        String openedBy,
        Instant closedAt,
        String closedBy,
        MoneyDto openingCash,
        MoneyDto incomeTotal,
        MoneyDto expenseTotal,
        MoneyDto expectedCash,
        MoneyDto nonCashNet,
        MoneyDto countedCash,
        MoneyDto difference,
        String differenceNote
) {

    public static CashSessionResponse from(CashSession session, CashSessionBalance balance) {
        return new CashSessionResponse(
                session.getId(),
                session.getCashRegisterId(),
                session.getStatus().name(),
                session.getOpenedAt(),
                session.getOpenedBy(),
                session.getClosedAt(),
                session.getClosedBy(),
                MoneyDto.from(session.openingCash()),
                MoneyDto.from(balance.income()),
                MoneyDto.from(balance.expense()),
                MoneyDto.from(session.isOpen() ? balance.expectedCash() : session.expectedCash()),
                MoneyDto.from(balance.nonCashNet()),
                MoneyDto.from(session.countedCash()),
                MoneyDto.from(session.difference()),
                session.getDifferenceNote()
        );
    }
}
