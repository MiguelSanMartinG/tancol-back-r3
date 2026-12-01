package com.main.tancol.proveedor.service;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.proveedor.dto.request.InformacionFiscalRequestDTO;
import com.main.tancol.proveedor.dto.request.ProveedorRequestDTO;
import com.main.tancol.proveedor.entity.InformacionFiscal;
import com.main.tancol.proveedor.entity.ProveedorEntity;
import com.main.tancol.proveedor.entity.TipoProveedorEntity;
import com.main.tancol.proveedor.enums.TipoPago;
import com.main.tancol.proveedor.repositories.ProveedorRepository;
import com.main.tancol.proveedor.repositories.TipoProveedorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProveedorImportacionServiceTest {

    private static final UUID ID_TIPO = UUID.randomUUID();

    @Mock
    private ProveedorRepository repository;
    @Mock
    private TipoProveedorRepository tipoProveedorRepository;

    private ProveedorImportacionService service;
    private TipoProveedorEntity tipo;

    @BeforeEach
    void preparar() {
        tipo = new TipoProveedorEntity();
        tipo.setId(ID_TIPO);
        tipo.setNombre("Gas");

        // Sin BD: flush sin efecto.
        service = new ProveedorImportacionService(repository, tipoProveedorRepository) {
            @Override
            protected void sincronizar() {
            }
        };
    }

    @Test
    void creaNuevos() {
        when(tipoProveedorRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Gas del Norte", TipoPago.CONTADO)),
                fila(3, altaConLista("Pipas Sur", TipoPago.CREDITO))));

        assertEquals(2, r.size());
        assertEquals(2, r.get(0).fila());
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertNotNull(r.get(0).id());
        assertEquals(EstadoImportacion.CREADO, r.get(1).estado());
        verify(repository).saveAll(ArgumentMatchers.<Iterable<ProveedorEntity>>argThat(lista -> {
            List<ProveedorEntity> proveedores = new ArrayList<>();
            lista.forEach(proveedores::add);
            return proveedores.size() == 2
                    && proveedores.get(0).getTiposProveedor().contains(tipo)
                    && proveedores.get(1).getTiposProveedor().contains(tipo)
                    && proveedores.get(1).getCondicionPago() == TipoPago.CREDITO;
        }));
    }

    @Test
    void existenteSeOmitePorDefecto() {
        ProveedorEntity existente = existente("Gas del Norte");
        when(tipoProveedorRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("  gas DEL norte ", TipoPago.CONTADO))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(ProveedorImportacionService.MSG_YA_EXISTE, r.get(0).motivo());
        assertEquals(existente.getId(), r.get(0).id());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void existenteSeActualizaSinBorrarCamposVacios() {
        ProveedorEntity existente = existente("Gas del Norte");
        existente.setCorreo("gas@correo.com");
        existente.setTelefono("111");
        existente.setCondicionPago(TipoPago.CONTADO);
        TipoProveedorEntity tipoViejo = new TipoProveedorEntity();
        tipoViejo.setId(UUID.randomUUID());
        existente.setTiposProveedor(new LinkedHashSet<>(List.of(tipoViejo)));
        existente.setInformacionFiscal(InformacionFiscal.builder().razonSocial("Vieja SA").rfc("RFC1").build());
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));
        simularSaveAll();

        InformacionFiscalRequestDTO fiscal = InformacionFiscalRequestDTO.builder()
                .razonSocial("Nueva SA")
                .rfc("")
                .build();
        ProveedorRequestDTO dto = new ProveedorRequestDTO("GAS DEL NORTE", null, null, null, null,
                "", "222", null, fiscal, null);

        List<ImportacionResultadoDTO> r = service.importar(lote(true, fila(7, dto)));

        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(0).estado());
        assertEquals(existente.getId(), r.get(0).id());
        assertEquals("Gas del Norte", existente.getNombreComercial());
        assertEquals("gas@correo.com", existente.getCorreo());
        assertEquals("222", existente.getTelefono());
        assertEquals(TipoPago.CONTADO, existente.getCondicionPago());
        assertTrue(existente.getTiposProveedor().contains(tipoViejo));
        assertEquals("Nueva SA", existente.getInformacionFiscal().getRazonSocial());
        assertEquals("RFC1", existente.getInformacionFiscal().getRfc());
    }

    @Test
    void repetidoEnElLote() {
        when(tipoProveedorRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Pipas Sur", TipoPago.CONTADO)),
                fila(5, alta(" pipas sur", TipoPago.CONTADO))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("Repetido en el archivo: mismo nombre comercial que la fila 2.", r.get(1).motivo());
        assertNull(r.get(1).id());
    }

    @Test
    void tipoDeProveedorInexistente() {
        when(tipoProveedorRepository.findAllById(any())).thenReturn(List.of());
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Gas del Norte", TipoPago.CONTADO))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("No existe el tipo de proveedor indicado.", r.get(0).motivo());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void altaSinTipo() {
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());

        ProveedorRequestDTO dto = new ProveedorRequestDTO("Gas del Norte", null, null, TipoPago.CONTADO, null,
                null, null, null, null, null);
        List<ImportacionResultadoDTO> r = service.importar(lote(false, fila(2, dto)));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("El tipo de proveedor es obligatorio para dar de alta.", r.get(0).motivo());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void creditoSinDiasEsError() {
        when(tipoProveedorRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        List<ImportacionResultadoDTO> r = service.importar(lote(false, fila(2, alta("Gas a crédito", TipoPago.CREDITO))));
        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("Para pago a crédito se requieren los días de crédito.", r.get(0).motivo());
    }

    @Test
    void creditoConDiasSeGuarda() {
        when(tipoProveedorRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();
        ProveedorRequestDTO dto = new ProveedorRequestDTO("Gas a crédito", ID_TIPO, null, TipoPago.CREDITO, 30L,
                null, null, null, null, null);
        List<ImportacionResultadoDTO> r = service.importar(lote(false, fila(2, dto)));
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
    }

    @Test
    void masDeMilFilasLanzaError() {
        List<ImportacionFilaDTO<ProveedorRequestDTO>> filas = new ArrayList<>();
        for (int i = 0; i < 1001; i++) {
            filas.add(new ImportacionFilaDTO<>(i + 2, alta("Proveedor " + i, TipoPago.CONTADO)));
        }

        GenericExeption ex = assertThrows(GenericExeption.class,
                () -> service.importar(new ImportacionLoteDTO<>(false, filas)));
        assertEquals("Máximo 1000 filas por lote.", ex.getMessage());
    }

    // --- utilidades ---

    private void simularSaveAll() {
        when(repository.saveAll(ArgumentMatchers.<ProveedorEntity>anyIterable())).thenAnswer(inv -> {
            Iterable<ProveedorEntity> lista = inv.getArgument(0);
            lista.forEach(p -> {
                if (p.getId() == null) {
                    p.setId(UUID.randomUUID());
                }
            });
            return lista;
        });
    }

    private static ProveedorRequestDTO alta(String nombre, TipoPago pago) {
        return new ProveedorRequestDTO(nombre, ID_TIPO, null, pago, null, null, null, null, null, null);
    }

    private static ProveedorRequestDTO altaConLista(String nombre, TipoPago pago) {
        return new ProveedorRequestDTO(nombre, null, List.of(ID_TIPO), pago, pago == TipoPago.CREDITO ? 15L : null, null, null, null, null, null);
    }

    private static ProveedorEntity existente(String nombre) {
        ProveedorEntity p = new ProveedorEntity();
        p.setId(UUID.randomUUID());
        p.setNombreComercial(nombre);
        return p;
    }

    private static ImportacionFilaDTO<ProveedorRequestDTO> fila(int numero, ProveedorRequestDTO dto) {
        return new ImportacionFilaDTO<>(numero, dto);
    }

    @SafeVarargs
    private static ImportacionLoteDTO<ProveedorRequestDTO> lote(boolean actualizar,
                                                               ImportacionFilaDTO<ProveedorRequestDTO>... filas) {
        return new ImportacionLoteDTO<>(actualizar, List.of(filas));
    }
}
