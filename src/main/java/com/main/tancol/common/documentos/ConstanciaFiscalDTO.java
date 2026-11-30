package com.main.tancol.common.documentos;

import com.main.tancol.common.exceptions.exeption.GenericExeption;

import java.time.LocalDate;

/**
 * {@code constanciaFiscal} en crear / editar / consultar cliente y proveedor (Buzón 15).
 * {@code null} = sin constancia; {@code fechaVigencia null} = sin vigencia. Fechas en yyyy-MM-dd.
 */
public record ConstanciaFiscalDTO(String archivo, LocalDate fechaEmision, LocalDate fechaVigencia) {

    /** Lo que se guarda: null si no viene o no trae archivo. Valida el nombre del archivo y las fechas. */
    public static ConstanciaFiscal aEntidad(ConstanciaFiscalDTO dto) {
        if (dto == null || dto.archivo() == null || dto.archivo().isBlank()) {
            return null;
        }
        String archivo = dto.archivo().trim();
        if (!ArchivosDocumento.NOMBRE.matcher(archivo).matches()) {
            throw new GenericExeption("El archivo de la constancia fiscal no es válido; vuelve a subirlo.");
        }
        if (dto.fechaEmision() != null && dto.fechaVigencia() != null && dto.fechaVigencia().isBefore(dto.fechaEmision())) {
            throw new GenericExeption("La vigencia de la constancia fiscal no puede ser anterior a su fecha de emisión.");
        }
        return new ConstanciaFiscal(archivo, dto.fechaEmision(), dto.fechaVigencia());
    }

    public static ConstanciaFiscalDTO desdeEntidad(ConstanciaFiscal c) {
        if (c == null || c.getArchivo() == null) {
            return null;
        }
        return new ConstanciaFiscalDTO(c.getArchivo(), c.getFechaEmision(), c.getFechaVigencia());
    }
}
