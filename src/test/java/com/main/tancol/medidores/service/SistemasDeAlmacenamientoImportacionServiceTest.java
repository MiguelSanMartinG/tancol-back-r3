package com.main.tancol.medidores.service;

import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.empleados.entities.DepartamentoEntity;
import com.main.tancol.empleados.repositories.DepartamentoRepository;
import com.main.tancol.medidores.dto.request.SistemasDeAlmacenamientoRequestDTO;
import com.main.tancol.medidores.entities.SistemasDeAlmacenamientoEntity;
import com.main.tancol.medidores.repositories.SistemasDeAlmacenamientoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SistemasDeAlmacenamientoImportacionServiceTest {

    private static final UUID ID_DEPTO = UUID.randomUUID();

    @Mock
    private SistemasDeAlmacenamientoRepository repository;
    @Mock
    private DepartamentoRepository departamentoRepository;

    private SistemasDeAlmacenamientoImportacionService service;
    private DepartamentoEntity departamento;

    @BeforeEach
    void preparar() {
        service = new SistemasDeAlmacenamientoImportacionService(repository, departamentoRepository);
        departamento = new DepartamentoEntity();
        departamento.setId(ID_DEPTO);
    }

    @Test
    void creaNuevos() {
        when(departamentoRepository.findAllById(any())).thenReturn(List.of(departamento));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, dto(ID_DEPTO, "5000", " Tanque 1 ", "T1")),
                fila(3, dto(null, null, "Tanque 2", null))));

        assertEquals(2, r.size());
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertNotNull(r.get(0).id());
        assertEquals(EstadoImportacion.CREADO, r.get(1).estado());
        verify(repository).saveAll(ArgumentMatchers.<Iterable<SistemasDeAlmacenamientoEntity>>argThat(lista -> {
            List<SistemasDeAlmacenamientoEntity> sistemas = new ArrayList<>();
            lista.forEach(sistemas::add);
            SistemasDeAlmacenamientoEntity t1 = sistemas.get(0);
            return sistemas.size() == 2
                    && t1.getNombre().equals("Tanque 1")
                    && t1.getAlias().equals("T1")
                    && t1.getCapacidad().compareTo(new BigDecimal("5000")) == 0
                    && t1.getDepartamento() == departamento;
        }));
    }

    @Test
    void existenteSeOmitePorDefecto() {
        SistemasDeAlmacenamientoEntity existente = existente("Tanque 1");
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, dto(null, "10", " tanque 1", null))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(SistemasDeAlmacenamientoImportacionService.MSG_YA_EXISTE, r.get(0).motivo());
        assertEquals(existente.getId(), r.get(0).id());
        assertEquals(0, existente.getCapacidad().compareTo(new BigDecimal("1000")));
        verify(repository, never()).saveAll(any());
    }

    @Test
    void existenteSeActualizaSinBorrarCamposVacios() {
        DepartamentoEntity anterior = new DepartamentoEntity();
        anterior.setId(UUID.randomUUID());
        SistemasDeAlmacenamientoEntity existente = existente("Tanque 1");
        existente.setDepartamento(anterior);
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(true,
                fila(2, dto(null, "2500", "TANQUE 1", ""))));

        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(0).estado());
        assertEquals(existente.getId(), r.get(0).id());
        assertEquals("Tanque 1", existente.getNombre());
        assertEquals("ALIAS", existente.getAlias());
        assertEquals(0, existente.getCapacidad().compareTo(new BigDecimal("2500")));
        assertSame(anterior, existente.getDepartamento());
    }

    @Test
    void repetidoEnElLote() {
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, dto(null, null, "Tanque 1", null)),
                fila(3, dto(null, null, "tanque 1", null))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("Repetido en el archivo: mismo nombre que la fila 2.", r.get(1).motivo());
        assertNull(r.get(1).id());
    }

    @Test
    void departamentoInexistenteYCapacidadNegativa() {
        when(departamentoRepository.findAllById(any())).thenReturn(List.of());
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, dto(UUID.randomUUID(), null, "Tanque 1", null)),
                fila(3, dto(null, "-1", "Tanque 2", null))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("No existe el departamento indicado.", r.get(0).motivo());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("La capacidad no puede ser negativa.", r.get(1).motivo());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void masDeMilFilasLanzaError() {
        List<ImportacionFilaDTO<SistemasDeAlmacenamientoRequestDTO>> filas = new ArrayList<>();
        for (int i = 0; i < 1001; i++) {
            filas.add(new ImportacionFilaDTO<>(i + 2, dto(null, null, "Tanque " + i, null)));
        }

        GenericExeption ex = assertThrows(GenericExeption.class,
                () -> service.importar(new ImportacionLoteDTO<>(false, filas)));
        assertEquals("Máximo 1000 filas por lote.", ex.getMessage());
    }

    // --- utilidades ---

    private void simularSaveAll() {
        when(repository.saveAll(ArgumentMatchers.<SistemasDeAlmacenamientoEntity>anyIterable())).thenAnswer(inv -> {
            Iterable<SistemasDeAlmacenamientoEntity> lista = inv.getArgument(0);
            lista.forEach(s -> {
                if (s.getId() == null) {
                    s.setId(UUID.randomUUID());
                }
            });
            return lista;
        });
    }

    private static SistemasDeAlmacenamientoRequestDTO dto(UUID idDepto, String capacidad, String nombre, String alias) {
        return new SistemasDeAlmacenamientoRequestDTO(
                idDepto, capacidad == null ? null : new BigDecimal(capacidad), nombre, alias);
    }

    private static SistemasDeAlmacenamientoEntity existente(String nombre) {
        SistemasDeAlmacenamientoEntity s = new SistemasDeAlmacenamientoEntity();
        s.setId(UUID.randomUUID());
        s.setNombre(nombre);
        s.setAlias("ALIAS");
        s.setCapacidad(new BigDecimal("1000"));
        return s;
    }

    private static ImportacionFilaDTO<SistemasDeAlmacenamientoRequestDTO> fila(
            int numero, SistemasDeAlmacenamientoRequestDTO dto) {
        return new ImportacionFilaDTO<>(numero, dto);
    }

    @SafeVarargs
    private static ImportacionLoteDTO<SistemasDeAlmacenamientoRequestDTO> lote(
            boolean actualizar, ImportacionFilaDTO<SistemasDeAlmacenamientoRequestDTO>... filas) {
        return new ImportacionLoteDTO<>(actualizar, List.of(filas));
    }
}
