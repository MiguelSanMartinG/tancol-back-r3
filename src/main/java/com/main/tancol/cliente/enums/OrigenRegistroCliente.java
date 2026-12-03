package com.main.tancol.cliente.enums;

/** Desde dónde se dio de alta el cliente (Buzón 20). Se fija al crear y no cambia después. */
public enum OrigenRegistroCliente {
    /** Alta normal desde Clientes (y clientes creados desde un empleado). */
    CATALOGO,
    /** Registrado al vuelo desde la liquidación o la caja: queda por completar. */
    LIQUIDACION,
    /** Alta por el asistente de importación. */
    IMPORTACION
}
