package com.main.tancol.cliente.service;

import com.main.tancol.cliente.dto.request.ClienteRequestDTO;
import com.main.tancol.cliente.entities.ClienteEntity;
import com.main.tancol.cliente.entities.TipoClienteEntity;
import com.main.tancol.cliente.enums.OrigenRegistroCliente;
import com.main.tancol.cliente.enums.TipoNombreHistorial;
import com.main.tancol.cliente.repositories.ClienteRepository;
import com.main.tancol.cliente.repositories.TiposClientesRepository;
import com.main.tancol.common.exceptions.exeption.GenericExeption;
import com.main.tancol.common.importacion.EstadoImportacion;
import com.main.tancol.common.importacion.ImportacionFilaDTO;
import com.main.tancol.common.importacion.ImportacionLoteDTO;
import com.main.tancol.common.importacion.ImportacionResultadoDTO;
import com.main.tancol.logistica.repositories.RutasRepository;
import com.main.tancol.proveedor.dto.request.InformacionFiscalRequestDTO;
import com.main.tancol.proveedor.entity.InformacionFiscal;
import com.main.tancol.proveedor.enums.TipoPago;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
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
class ClienteImportacionServiceTest {

    private static final UUID ID_TIPO = UUID.randomUUID();
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 1, 15, 0, 0);

    @Mock
    private ClienteRepository repository;
    @Mock
    private TiposClientesRepository tiposClientesRepository;
    @Mock
    private RutasRepository rutasRepository;
    @Mock
    private ClienteService clienteService;

    private ClienteImportacionService service;
    private TipoClienteEntity tipo;

    @BeforeEach
    void preparar() {
        tipo = new TipoClienteEntity();
        tipo.setId(ID_TIPO);
        tipo.setNombre("Mayoreo");

        // Sin BD: ids externos consecutivos desde 100 y flush sin efecto.
        service = new ClienteImportacionService(repository, tiposClientesRepository, rutasRepository, clienteService) {
            @Override
            protected List<Integer> siguientesIdsExternos(int cantidad) {
                List<Integer> ids = new ArrayList<>();
                for (int i = 0; i < cantidad; i++) {
                    ids.add(100 + i);
                }
                return ids;
            }

            @Override
            protected void sincronizar() {
            }
        };
    }

    @Test
    void creaNuevos() {
        when(tiposClientesRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Abarrotes Lupita", "contado", null)),
                fila(3, alta("Tienda Don Pepe", "CREDITO", 15L))));

        assertEquals(2, r.size());
        assertEquals(2, r.get(0).fila());
        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertNotNull(r.get(0).id());
        assertEquals(3, r.get(1).fila());
        assertEquals(EstadoImportacion.CREADO, r.get(1).estado());
        verify(repository).saveAll(ArgumentMatchers.<Iterable<ClienteEntity>>argThat(lista -> {
            List<ClienteEntity> clientes = new ArrayList<>();
            lista.forEach(clientes::add);
            return clientes.size() == 2
                    && clientes.get(0).getIdCliente() == 100
                    && clientes.get(1).getIdCliente() == 101
                    && clientes.get(1).getTipoPago() == TipoPago.CREDITO
                    // Buzón 20: lo importado queda marcado como IMPORTACION y completo.
                    && clientes.stream().allMatch(c -> c.getOrigenRegistro() == OrigenRegistroCliente.IMPORTACION
                            && !c.isRegistroIncompleto());
        }));
    }

    @Test
    void existenteSeOmitePorDefecto() {
        ClienteEntity existente = existente("Abarrotes Lupita");
        when(tiposClientesRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("  abarrotes LUPITA ", "CONTADO", null))));

        assertEquals(EstadoImportacion.OMITIDO, r.get(0).estado());
        assertEquals(ClienteImportacionService.MSG_YA_EXISTE, r.get(0).motivo());
        assertEquals(existente.getId(), r.get(0).id());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void existenteSeActualizaSinBorrarCamposVacios() {
        ClienteEntity existente = existente("Abarrotes Lupita");
        existente.setCorreo("lupita@correo.com");
        existente.setTelefono("111");
        existente.setTipoPago(TipoPago.CONTADO);
        existente.setInformacionFiscal(InformacionFiscal.builder().razonSocial("Vieja SA").rfc("RFC1").build());
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of(existente));
        simularSaveAll();

        InformacionFiscalRequestDTO fiscal = InformacionFiscalRequestDTO.builder()
                .razonSocial("Nueva SA")
                .rfc("")
                .build();
        ClienteRequestDTO dto = new ClienteRequestDTO("ABARROTES LUPITA", null, null, null, null,
                "", "222", null, fiscal, null, null, null, null, null);

        List<ImportacionResultadoDTO> r = service.importar(lote(true, fila(7, dto)));

        assertEquals(EstadoImportacion.ACTUALIZADO, r.get(0).estado());
        assertEquals(existente.getId(), r.get(0).id());
        assertEquals("Abarrotes Lupita", existente.getNombreComercial());
        assertEquals("lupita@correo.com", existente.getCorreo());
        assertEquals("222", existente.getTelefono());
        assertEquals(TipoPago.CONTADO, existente.getTipoPago());
        assertEquals("Nueva SA", existente.getInformacionFiscal().getRazonSocial());
        assertEquals("RFC1", existente.getInformacionFiscal().getRfc());
        verify(clienteService).registrarCambioHistorial(
                existente, TipoNombreHistorial.RAZON_SOCIAL, "Vieja SA", "Nueva SA");
    }

    @Test
    void repetidoEnElLote() {
        when(tiposClientesRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());
        simularSaveAll();

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Tienda Don Pepe", "CONTADO", null)),
                fila(5, alta(" tienda don pepe", "CONTADO", null))));

        assertEquals(EstadoImportacion.CREADO, r.get(0).estado());
        assertEquals(EstadoImportacion.ERROR, r.get(1).estado());
        assertEquals("Repetido en el archivo: mismo nombre comercial que la fila 2.", r.get(1).motivo());
        assertNull(r.get(1).id());
    }

    @Test
    void tipoDeClienteInexistente() {
        when(tiposClientesRepository.findAllById(any())).thenReturn(List.of());
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Abarrotes Lupita", "CONTADO", null))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertEquals("No existe el tipo de cliente indicado.", r.get(0).motivo());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void creditoSinDias() {
        when(tiposClientesRepository.findAllById(any())).thenReturn(List.of(tipo));
        when(repository.findActivosPorNombres(anyCollection())).thenReturn(List.of());

        List<ImportacionResultadoDTO> r = service.importar(lote(false,
                fila(2, alta("Abarrotes Lupita", "credito", null))));

        assertEquals(EstadoImportacion.ERROR, r.get(0).estado());
        assertTrue(r.get(0).motivo().contains("días de crédito"));
        verify(repository, never()).saveAll(any());
    }

    @Test
    void masDeMilFilasLanzaError() {
        List<ImportacionFilaDTO<ClienteRequestDTO>> filas = new ArrayList<>();
        for (int i = 0; i < 1001; i++) {
            filas.add(new ImportacionFilaDTO<>(i + 2, alta("Cliente " + i, "CONTADO", null)));
        }

        GenericExeption ex = assertThrows(GenericExeption.class,
                () -> service.importar(new ImportacionLoteDTO<>(false, filas)));
        assertEquals("Máximo 1000 filas por lote.", ex.getMessage());
    }

    // --- utilidades ---

    private void simularSaveAll() {
        when(repository.saveAll(ArgumentMatchers.<ClienteEntity>anyIterable())).thenAnswer(inv -> {
            Iterable<ClienteEntity> lista = inv.getArgument(0);
            lista.forEach(c -> {
                if (c.getId() == null) {
                    c.setId(UUID.randomUUID());
                }
            });
            return lista;
        });
    }

    private static ClienteRequestDTO alta(String nombre, String tipoPago, Long dias) {
        return new ClienteRequestDTO(nombre, ID_TIPO, tipoPago, dias, FECHA,
                null, null, null, null, null, null, null, null, null);
    }

    private static ClienteEntity existente(String nombre) {
        ClienteEntity c = new ClienteEntity();
        c.setId(UUID.randomUUID());
        c.setNombreComercial(nombre);
        return c;
    }

    private static ImportacionFilaDTO<ClienteRequestDTO> fila(int numero, ClienteRequestDTO dto) {
        return new ImportacionFilaDTO<>(numero, dto);
    }

    @SafeVarargs
    private static ImportacionLoteDTO<ClienteRequestDTO> lote(boolean actualizar,
                                                             ImportacionFilaDTO<ClienteRequestDTO>... filas) {
        return new ImportacionLoteDTO<>(actualizar, List.of(filas));
    }
}
