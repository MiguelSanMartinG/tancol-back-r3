package com.main.tancol.cliente.service;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.cliente.dto.request.TiposClientesRequestDTO;
import com.main.tancol.cliente.entities.TipoClienteEntity;
import com.main.tancol.cliente.repositories.TiposClientesRepository;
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
class TiposClientesImportacionServiceTest {

    @Mock
    private TiposClientesRepository repository;

    private TiposClientesImportacionService service;

    @BeforeEach
    void preparar() {
        service = new TiposClientesImportacionService(repository);
    }

    @Test
    void creaNuevos() {
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new TiposClientesRequestDTO(" Mayoreo ", "MAY")),
                fila(3, new TiposClientesRequestDTO("Menudeo", null))));

        assertEquals(2, r.size());
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(2, r.get(0).fila());
        assertNotNull(r.get(0).id());
        assertEquals(EstadoImportacion.CREADO, r.get(1).estado());
        verify(repository).saveAll(ArgumentMatchers.<Iterable<TipoClienteEntity>>argThat(lista -> {
            List<TipoClienteEntity> tipos = new ArrayList<>();
            lista.forEach(tipos::add);
            return tipos.size() == 2 && tipos.get(0).getNombre().equals("Mayoreo")
                    && tipos.get(0).getAlias().equals("MAY");
        }));
    }

    @Test
    void existenteSeOmitePorDefecto() {
        TipoClienteEntity existente = existente("Mayoreo", "MAY");
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new TiposClientesRequestDTO("  mayoreo ", "OTRO"))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(TiposClientesImportacionService.MSG_YA_EXISTE, r.get(0).motivo());
        assertEquals(existente.getId(), r.get(0).id());
        assertEquals("MAY", existente.getAlias());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void existenteSeActualizaSinBorrarCamposVacios() {
        TipoClienteEntity mayoreo = existente("Mayoreo", "MAY");
        TipoClienteEntity ruta = existente("Ruta", "RT");
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(mayoreo, ruta));
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(true,
                fila(2, new TiposClientesRequestDTO("MAYOREO", "MAY-2")),
                fila(3, new TiposClientesRequestDTO("RUTA", ""))));

        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(0).estado());
        assertEquals(mayoreo.getId(), r.get(0).id());
        assertEquals("Mayoreo", mayoreo.getNombre());
        assertEquals("MAY-2", mayoreo.getAlias());
        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(1).estado());
        assertEquals("RT", ruta.getAlias());
    }

    @Test
    void repetidoEnElLote() {
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new TiposClientesRequestDTO("Mayoreo", null)),
                fila(4, new TiposClientesRequestDTO(" MAYOREO", null))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("Repetido en el archivo: mismo nombre que la fila 2.", r.get(1).motivo());
        assertNull(r.get(1).id());
    }

    @Test
    void nombreVacioEsError() {
        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, new TiposClientesRequestDTO("  ", "MAY"))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("El nombre es obligatorio.", r.get(0).motivo());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void masDeMilFilasLanzaError() {
        List<ImportacionFilaDTO<TiposClientesRequestDTO>> filas = new ArrayList<>();
        for (int i = 0; i < 1001; i++) {
            filas.add(new ImportacionFilaDTO<>(i + 2, new TiposClientesRequestDTO("Tipo " + i, null)));
        }

        GenericExeption ex = assertThrows(GenericExeption.class,
                () -> service.importar(new ImportacionLoteDTO<>(false, filas)));
        assertEquals("Máximo 1000 filas por lote.", ex.getMessage());
    }

    // --- utilidades ---

    private void simularSaveAll() {
        when(repository.saveAll(ArgumentMatchers.<TipoClienteEntity>anyIterable())).thenAnswer(inv -> {
            Iterable<TipoClienteEntity> lista = inv.getArgument(0);
            lista.forEach(t -> {
                if (t.getId() == null) {
                    t.setId(UUID.randomUUID());
                }
            });
            return lista;
        });
    }

    private static TipoClienteEntity existente(String nombre, String alias) {
        TipoClienteEntity t = new TipoClienteEntity();
        t.setId(UUID.randomUUID());
        t.setNombre(nombre);
        t.setAlias(alias);
        return t;
    }

    private static ImportacionFilaDTO<TiposClientesRequestDTO> fila(int numero, TiposClientesRequestDTO dto) {
        return new ImportacionFilaDTO<>(numero, dto);
    }

    @SafeVarargs
    private static ImportacionLoteDTO<TiposClientesRequestDTO> lote(
            boolean actualizar, ImportacionFilaDTO<TiposClientesRequestDTO>... filas) {
        return new ImportacionLoteDTO<>(actualizar, List.of(filas));
    }
}
