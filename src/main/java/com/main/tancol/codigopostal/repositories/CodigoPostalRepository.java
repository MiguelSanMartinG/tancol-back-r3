package com.main.tancol.codigopostal.repositories;

import com.main.tancol.codigopostal.entities.CodigoPostalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CodigoPostalRepository extends JpaRepository<CodigoPostalEntity, Long> {

    List<CodigoPostalEntity> findByCodigoPostalOrderByOrdenAsc(String codigoPostal);
}
