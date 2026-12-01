package com.palacios_chacana.tcgstore.module.compras.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Compra de un Cliente (tabla "orders" en Supabase).
 * El BFF la crea en estado PENDIENTE y publica "compra.creada" en Kafka; los dos consumers de pago
 * completan cada uno su parte: payment_status (cobro) y stock_status (inventario).
 */
@Entity
@Table(name = "orders")
public class Compra {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String ERROR = "ERROR";

    @Id
    @Column(length = 36)
    private String id;

    private String buyer;       // email del comprador (sale del JWT de Cognito)
    private String buyerId;     // "sub" de Cognito: identifica al usuario aunque cambie su email
    private Double total;

    @Column(length = 20)
    private String status;          // PENDIENTE | COMPLETADA | RECHAZADA | ERROR

    @Column(length = 20)
    private String paymentStatus;   // PENDIENTE | APROBADO | RECHAZADO | ANULADO | REEMBOLSADO  (consumer pago-cobro)

    @Column(length = 20)
    private String stockStatus;     // PENDIENTE | DESCONTADO | SIN_STOCK | NO_APLICA | DEVUELTO (consumer pago-inventario)

    private Instant createdAt;
    private Instant updatedAt;

    @OneToMany(mappedBy = "compra", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("cardName ASC")
    private List<CompraItem> items = new ArrayList<>();

    protected Compra() {
        // requerido por JPA
    }

    public Compra(String id, String buyer, String buyerId) {
        this.id = id;
        this.buyer = buyer;
        this.buyerId = buyerId;
        this.status = PENDIENTE;
        this.paymentStatus = PENDIENTE;
        this.stockStatus = PENDIENTE;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void addItem(CompraItem item) {
        item.setCompra(this);
        items.add(item);
    }

    public void marcarError() {
        this.status = ERROR;
        this.updatedAt = Instant.now();
    }

    public String getId() { return id; }
    public String getBuyer() { return buyer; }
    public String getBuyerId() { return buyerId; }
    public Double getTotal() { return total; }
    public void setTotal(Double total) { this.total = total; }
    public String getStatus() { return status; }
    public String getPaymentStatus() { return paymentStatus; }
    public String getStockStatus() { return stockStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<CompraItem> getItems() { return items; }
}
