package com.palacios_chacana.tcgstore.module.compras;

import com.palacios_chacana.tcgstore.module.compras.dto.CompraRequestDto;
import com.palacios_chacana.tcgstore.module.compras.dto.CompraResponseDto;
import com.palacios_chacana.tcgstore.module.compras.entity.Compra;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/compras")
public class CompraController {

    private final CompraService compraService;

    public CompraController(CompraService compraService) {
        this.compraService = compraService;
    }

    // Botón "Confirmar compra" del carrito -> POST /api/compras.
    // 202 Accepted: la compra quedó registrada y en Kafka, pero el cobro y el stock se procesan después.
    @PreAuthorize("hasRole('Cliente')")
    @PostMapping
    public ResponseEntity<Map<String, Object>> comprar(
            @Valid @RequestBody CompraRequestDto request,
            @AuthenticationPrincipal Jwt jwt) {
        Compra compra = compraService.crear(request, jwt);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.<String, Object>of(
                "compraId", compra.getId(),
                "status", compra.getStatus(),
                "total", compra.getTotal()));
    }

    // Página "Mis compras" -> GET /api/compras/mias (solo las del usuario del token).
    @PreAuthorize("hasRole('Cliente')")
    @GetMapping("/mias")
    public List<CompraResponseDto> misCompras(@AuthenticationPrincipal Jwt jwt) {
        return compraService.misCompras(jwt);
    }

    // Errores de negocio (stock insuficiente, Kafka caído...) con un mensaje legible para el front.
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> onError(ResponseStatusException ex) {
        String message = ex.getReason() != null ? ex.getReason() : "No se pudo procesar la compra";
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", message));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> onInvalid(MethodArgumentNotValidException ex) {
        return ResponseEntity.badRequest().body(Map.of("message", "Datos de compra inválidos"));
    }
}
