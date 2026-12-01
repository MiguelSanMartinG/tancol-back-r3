package com.main.tancol.proveedor.service;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.proveedor.dto.request.TipoProveedorRequestDTO;
import com.main.tancol.proveedor.entity.TipoProveedorEntity;
import com.main.tancol.proveedor.repositories.TipoProveedorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TipoProveedorImportacionServiceTest {

    @Mock
    private TipoProveedorRepository repository;

    private TipoProveedorImportacionService service;

    @BeforeEach
    void preparar() {
        service = new TipoProveedorImportacionService(repository);
    }

    @Test
    void creaNuevos() {
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new TipoProveedorRequestDTO(" Gas ", "GAS")),
                fila(3, new TipoProveedorRequestDTO("Refacciones", null))));

        assertEquals(2, r.size());
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(2, r.get(0).fila());
        assertNotNull(r.get(0).id());
        assertEquals(EstadoImportacion.CREADO, r.get(1).estado());
        verify(repository).saveAll(ArgumentMatchers.<Iterable<TipoProveedorEntity>>argThat(lista -> {
            List<TipoProveedorEntity> tipos = new ArrayList<>();
            lista.forEach(tipos::add);
            return tipos.size() == 2 && tipos.get(0).getNombre().equals("Gas")
                    && tipos.get(0).getAlias().equals("GAS");
        }));
    }

    @Test
    void existenteSeOmitePorDefecto() {
        TipoProveedorEntity existente = existente("Gas", "GAS");
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new TipoProveedorRequestDTO("  gas ", "OTRO"))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(TipoProveedorImportacionService.MSG_YA_EXISTE, r.get(0).motivo());
        assertEquals(existente.getId(), r.get(0).id());
        assertEquals("GAS", existente.getAlias());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void existenteSeActualizaSinBorrarCamposVacios() {
        TipoProveedorEntity gas = existente("Gas", "GAS");
        TipoProveedorEntity diesel = existente("Diésel", "DSL");
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(gas, diesel));
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(true,
                fila(2, new TipoProveedorRequestDTO("GAS", "GAS-LP")),
                fila(3, new TipoProveedorRequestDTO("diésel", ""))));

        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(0).estado());
        assertEquals(gas.getId(), r.get(0).id());
        assertEquals("Gas", gas.getNombre());
        assertEquals("GAS-LP", gas.getAlias());
        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(1).estado());
        assertEquals("DSL", diesel.getAlias());
    }

    @Test
    void repetidoEnElLote() {
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new TipoProveedorRequestDTO("Gas", null)),
                fila(4, new TipoProveedorRequestDTO(" GAS", null))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("Repetido en el archivo: mismo nombre que la fila 2.", r.get(1).motivo());
        assertNull(r.get(1).id());
    }

    @Test
    void nombreVacioEsError() {
        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new TipoProveedorRequestDTO("  ", "GAS"))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("El nombre es obligatorio.", r.get(0).motivo());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void masDeMilFilasLanzaError() {
        List<ImportacionFilaDTO<TipoProveedorRequestDTO>> filas = new ArrayList<>();
        for (int i = 0; i < 1001; i++) {
            filas.add(new ImportacionFilaDTO<>(i + 2, new TipoProveedorRequestDTO("Tipo " + i, null)));
        }

        GenericExeption ex = assertThrows(GenericExeption.class,
                () -> service.importar(new ImportacionLoteDTO<>(false, filas)));
        assertEquals("Máximo 1000 filas por lote.", ex.getMessage());
    }

    // --- utilidades ---

    private void simularSaveAll() {
        when(repository.saveAll(ArgumentMatchers.<TipoProveedorEntity>anyIterable())).thenAnswer(inv -> {
            Iterable<TipoProveedorEntity> lista = inv.getArgument(0);
            lista.forEach(t -> {
                if (t.getId() == null) {
                    t.setId(UUID.randomUUID());
                }
            });
            return lista;
        });
    }

    private static TipoProveedorEntity existente(String nombre, String alias) {
        TipoProveedorEntity t = new TipoProveedorEntity();
        t.setId(UUID.randomUUID());
        t.setNombre(nombre);
        t.setAlias(alias);
        return t;
    }

    private static ImportacionFilaDTO<TipoProveedorRequestDTO> fila(int numero, TipoProveedorRequestDTO dto) {
        return new ImportacionFilaDTO<>(numero, dto);
    }

    @SafeVarargs
    private static ImportacionLoteDTO<TipoProveedorRequestDTO> lote(
            boolean actualizar, ImportacionFilaDTO<TipoProveedorRequestDTO>... filas) {
        return new ImportacionLoteDTO<>(actualizar, List.of(filas));
    }
}
