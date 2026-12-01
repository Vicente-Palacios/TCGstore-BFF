package com.palacios_chacana.tcgstore.module.compras;

import com.palacios_chacana.tcgstore.module.compras.entity.Compra;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CompraRepository extends JpaRepository<Compra, String> {

    /** Últimas 50 compras de un usuario (por su "sub" de Cognito), de la más nueva a la más antigua. */
    List<Compra> findTop50ByBuyerIdOrderByCreatedAtDesc(String buyerId);
}
