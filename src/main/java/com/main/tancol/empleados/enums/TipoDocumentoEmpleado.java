package com.main.tancol.empleados.enums;

/**
 * Documentos del expediente de RH y los datos extra que acepta cada uno.
 * Todos aceptan fecha (emisión o inicio) y fecha de vigencia (null = sin vigencia).
 * mes = yyyy-MM; banco = banco y CLABE; estudios = nivel.
 */
public enum TipoDocumentoEmpleado {
    INE("INE", false, false, false),
    ACTA_NACIMIENTO("Acta de nacimiento", false, false, false),
    CURP("CURP", false, false, false),
    CONSTANCIA_SITUACION_FISCAL("Constancia de situación fiscal", true, false, false),
    COMPROBANTE_DOMICILIO("Comprobante de domicilio", true, false, false),
    IMSS("Hoja de asignación o vigencia IMSS", false, false, false),
    CARATULA_BANCARIA("Carátula bancaria", false, true, false),
    COMPROBANTE_ESTUDIOS("Comprobante de estudios", false, false, true),
    EXPERIENCIA_LABORAL("Experiencia laboral", false, false, false),
    CONTRATO("Contrato", false, false, false),
    LICENCIA_CONDUCIR("Licencia de conducir", false, false, false),
    ANTECEDENTES_NO_PENALES("Antecedentes no penales", false, false, false);

    /** Nombre legible (mismas etiquetas que DOCUMENTOS en el front). */
    private final String etiqueta;
    private final boolean mes;
    private final boolean banco;
    private final boolean estudios;

    TipoDocumentoEmpleado(String etiqueta, boolean mes, boolean banco, boolean estudios) {
        this.etiqueta = etiqueta;
        this.mes = mes;
        this.banco = banco;
        this.estudios = estudios;
    }

    public String etiqueta() { return etiqueta; }
    public boolean usaMes() { return mes; }
    public boolean usaBanco() { return banco; }
    public boolean usaEstudios() { return estudios; }
}
