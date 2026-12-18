package com.moneymanager.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ChatResponseDTO {
    private String reply;
    private boolean dataUpdated;
    private String downloadAction; // "EXPENSE_EXCEL", "INCOME_EXCEL", or null

    public ChatResponseDTO(String reply, boolean dataUpdated) {
        this(reply, dataUpdated, null);
    }
}