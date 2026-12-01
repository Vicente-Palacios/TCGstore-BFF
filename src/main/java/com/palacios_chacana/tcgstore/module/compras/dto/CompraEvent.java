package com.palacios_chacana.tcgstore.module.compras.dto;

import com.palacios_chacana.tcgstore.module.compras.entity.Compra;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Evento que el BFF publica en el tópico de Kafka "compras" (key = id de la compra).
 * Forma: {"type":"compra.creada","eventId":"...","occurredAt":"...","body":{orderId, buyer, buyerId, items, total, createdAt}}
 * Lo leen 3 grupos de consumers: pagos-cobro, pagos-inventario y logs.
 */
public record CompraEvent(String type, String eventId, Instant occurredAt, Body body) {

    public static final String CREADA = "compra.creada";

    public record Body(
            String orderId,
            String buyer,
            String buyerId,
            List<Item> items,
            Double total,
            Instant createdAt
    ) {
    }

    public record Item(String cardId, String name, Integer quantity, Double unitPrice) {
    }

    public static CompraEvent creada(Compra compra) {
        return new CompraEvent(CREADA, UUID.randomUUID().toString(), Instant.now(), new Body(
                compra.getId(),
                compra.getBuyer(),
                compra.getBuyerId(),
                compra.getItems().stream()
                        .map(i -> new Item(i.getCardId(), i.getCardName(), i.getQuantity(), i.getUnitPrice()))
                        .toList(),
                compra.getTotal(),
                compra.getCreatedAt()));
    }
}
