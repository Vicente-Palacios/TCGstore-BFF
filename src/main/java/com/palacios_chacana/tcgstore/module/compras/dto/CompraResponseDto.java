package com.palacios_chacana.tcgstore.module.compras.dto;

import com.palacios_chacana.tcgstore.module.compras.entity.Compra;

import java.time.Instant;
import java.util.List;

/** Una compra tal como la ve el Cliente en "Mis compras". */
public record CompraResponseDto(
        String id,
        String status,
        String paymentStatus,
        String stockStatus,
        Double total,
        Instant createdAt,
        Instant updatedAt,
        List<Item> items
) {
    public record Item(String cardId, String cardName, Integer quantity, Double unitPrice) {
    }

    public static CompraResponseDto from(Compra compra) {
        return new CompraResponseDto(
                compra.getId(),
                compra.getStatus(),
                compra.getPaymentStatus(),
                compra.getStockStatus(),
                compra.getTotal(),
                compra.getCreatedAt(),
                compra.getUpdatedAt(),
                compra.getItems().stream()
                        .map(i -> new Item(i.getCardId(), i.getCardName(), i.getQuantity(), i.getUnitPrice()))
                        .toList());
    }
}
