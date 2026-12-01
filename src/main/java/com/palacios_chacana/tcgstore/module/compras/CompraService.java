package com.palacios_chacana.tcgstore.module.compras;

import com.palacios_chacana.tcgstore.cards.CardRepository;
import com.palacios_chacana.tcgstore.cards.entity.Card;
import com.palacios_chacana.tcgstore.module.compras.client.CompraClient;
import com.palacios_chacana.tcgstore.module.compras.dto.CompraEvent;
import com.palacios_chacana.tcgstore.module.compras.dto.CompraRequestDto;
import com.palacios_chacana.tcgstore.module.compras.dto.CompraResponseDto;
import com.palacios_chacana.tcgstore.module.compras.entity.Compra;
import com.palacios_chacana.tcgstore.module.compras.entity.CompraItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CompraService {

    private static final Logger log = LoggerFactory.getLogger(CompraService.class);
    private static final int MAX_UNIDADES_POR_CARTA = 99;

    private final CompraRepository compraRepository;
    private final CardRepository cardRepository;
    private final CompraClient compraClient;
    private final ObjectMapper objectMapper;

    public CompraService(CompraRepository compraRepository, CardRepository cardRepository,
                         CompraClient compraClient, ObjectMapper objectMapper) {
        this.compraRepository = compraRepository;
        this.cardRepository = cardRepository;
        this.compraClient = compraClient;
        this.objectMapper = objectMapper;
    }

    /**
     * Registra la compra (PENDIENTE) y publica "compra.creada" en Kafka. Devuelve la compra creada.
     *
     * Sin @Transactional a propósito: compraRepository.save() confirma (COMMIT) la fila ANTES de publicar,
     * así cuando un consumer recibe el evento la compra ya existe en Supabase.
     * El cobro y el descuento de stock NO se hacen aquí: los hacen los consumers de forma asíncrona.
     */
    public Compra crear(CompraRequestDto request, Jwt jwt) {
        Map<String, Integer> cantidades = agrupar(request.items());

        // Precios y stock salen de la BD, no del front.
        Map<String, Card> cards = cardRepository.findAllById(cantidades.keySet()).stream()
                .collect(Collectors.toMap(Card::getId, Function.identity()));

        // El comprador sale del token, no del cuerpo: nadie puede comprar "a nombre de" otro.
        String email = jwt.getClaimAsString("email");
        Compra compra = new Compra(UUID.randomUUID().toString(),
                email != null ? email : jwt.getSubject(), jwt.getSubject());

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, Integer> e : cantidades.entrySet()) {
            Card card = cards.get(e.getKey());
            int cantidad = e.getValue();
            if (card == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Una de las cartas ya no existe en el catálogo");
            }
            if (card.getPrice() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La carta " + card.getName() + " no tiene precio");
            }
            // Validación previa para avisar al usuario de inmediato; el descuento real lo hace el consumer de inventario.
            int disponible = card.getStock() == null ? 0 : card.getStock();
            if (disponible < cantidad) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Stock insuficiente para " + card.getName() + " (disponible: " + disponible + ")");
            }
            compra.addItem(new CompraItem(card.getId(), card.getName(), cantidad, card.getPrice()));
            total = total.add(BigDecimal.valueOf(card.getPrice()).multiply(BigDecimal.valueOf(cantidad)));
        }
        compra.setTotal(total.setScale(2, RoundingMode.HALF_UP).doubleValue());

        compraRepository.save(compra);

        String evento = objectMapper.writeValueAsString(CompraEvent.creada(compra));
        try {
            String posicion = compraClient.publicar(compra.getId(), evento);
            log.info("Publicado {} compraId={} total={} kafka={}", CompraEvent.CREADA, compra.getId(), compra.getTotal(), posicion);
        } catch (ResponseStatusException ex) {
            // Kafka no recibió el evento: la compra queda en ERROR (nunca se va a procesar) y se informa al cliente.
            compra.marcarError();
            compraRepository.save(compra);
            throw ex;
        }
        return compra;
    }

    /** Compras del usuario autenticado (identificado por el "sub" del JWT). */
    @Transactional(readOnly = true)
    public List<CompraResponseDto> misCompras(Jwt jwt) {
        return compraRepository.findTop50ByBuyerIdOrderByCreatedAtDesc(jwt.getSubject()).stream()
                .map(CompraResponseDto::from)
                .toList();
    }

    /** Junta líneas repetidas de la misma carta y valida el máximo de unidades. */
    private Map<String, Integer> agrupar(List<CompraRequestDto.Item> items) {
        Map<String, Integer> cantidades = new LinkedHashMap<>();
        for (CompraRequestDto.Item item : items) {
            cantidades.merge(item.cardId().trim(), item.quantity(), Integer::sum);
        }
        cantidades.forEach((cardId, cantidad) -> {
            if (cantidad > MAX_UNIDADES_POR_CARTA) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Máximo " + MAX_UNIDADES_POR_CARTA + " unidades por carta");
            }
        });
        return cantidades;
    }
}
