package com.palacios_chacana.tcgstore.module.compras.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

/** Línea de una compra (tabla "order_items"): qué carta, cuántas unidades y a qué precio se vendió. */
@Entity
@Table(name = "order_items")
public class CompraItem {

    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Compra compra;

    private String cardId;
    private String cardName;    // se guarda el nombre del momento de la compra (la carta puede cambiar después)
    private Integer quantity;
    private Double unitPrice;   // precio tomado de la BD al comprar, nunca del front

    protected CompraItem() {
        // requerido por JPA
    }

    public CompraItem(String cardId, String cardName, Integer quantity, Double unitPrice) {
        this.id = UUID.randomUUID().toString();
        this.cardId = cardId;
        this.cardName = cardName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    void setCompra(Compra compra) { this.compra = compra; }

    public String getId() { return id; }
    public Compra getCompra() { return compra; }
    public String getCardId() { return cardId; }
    public String getCardName() { return cardName; }
    public Integer getQuantity() { return quantity; }
    public Double getUnitPrice() { return unitPrice; }
}
