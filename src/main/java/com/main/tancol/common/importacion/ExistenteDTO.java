package com.main.tancol.common.importacion;

import java.util.UUID;

/** Registro que ya existe: el valor tal como está en BD y su id. */
public record ExistenteDTO(String valor, UUID id) {}
