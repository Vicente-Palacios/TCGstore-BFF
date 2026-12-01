package com.palacios_chacana.tcgstore.module.compras.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Cuerpo de POST /api/compras. El front solo envía QUÉ cartas y CUÁNTAS:
 * el precio y el comprador los decide el servidor (BD y JWT), para que nadie pueda alterarlos.
 */
public record CompraRequestDto(
        @NotEmpty @Size(max = 20) List<@Valid @NotNull Item> items
) {
    public record Item(
            @NotBlank @Size(max = 255) String cardId,
            @NotNull @Min(1) @Max(99) Integer quantity
    ) {
    }
}
