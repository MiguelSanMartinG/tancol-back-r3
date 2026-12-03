package com.main.tancol.cliente.service;

import com.main.tancol.cliente.dto.request.ClienteRequestDTO;
import com.main.tancol.cliente.dto.response.ClienteResponseDTO;
import com.main.tancol.cliente.entities.ClienteEntity;
import com.main.tancol.cliente.entities.TipoClienteEntity;
import com.main.tancol.cliente.enums.OrigenRegistroCliente;
import com.main.tancol.cliente.repositories.ClienteNombreHistorialRepository;
import com.main.tancol.cliente.repositories.ClienteRepository;
import com.main.tancol.cliente.repositories.TiposClientesRepository;
import com.main.tancol.common.dto.PageResponse;
import com.main.tancol.empleados.entities.EmpleadosEntity;
import com.main.tancol.logistica.entities.rutas.RutasEntity;
import com.main.tancol.logistica.repositories.RutasRepository;
import com.main.tancol.notificacion.service.NotificacionService;
import com.main.tancol.proveedor.enums.TipoPago;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Buzón 20: origen del registro, marca «por completar» y aviso al crear desde la liquidación. */
@ExtendWith(MockitoExtension.class)
class ClienteServiceOrigenRegistroTest {

    private static final UUID ID_TIPO = UUID.randomUUID();
    private static final UUID ID_RUTA = UUID.randomUUID();
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 3, 0, 0);

    @Mock
    private ClienteRepository repository;
    @Mock
    private TiposClientesRepository tiposClientesRepository;
    @Mock
    private RutasRepository rutasRepository;
    @Mock
    private ClienteNombreHistorialRepository historialRepository;
    @Mock
    private NotificacionService notificacionService;

    private ClienteService service;
    private TipoClienteEntity tipo;

    @BeforeEach
    void preparar() {
        tipo = new TipoClienteEntity();
        tipo.setId(ID_TIPO);
        // Sin BD: el id externo sale de una secuencia.
        service = new ClienteService(repository, tiposClientesRepository, rutasRepository,
                historialRepository, notificacionService) {
            @Override
            public Integer getNextIdExterno() {
                return 500;
            }
        };
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void creaDesdeLiquidacionMarcaIncompletoYAvisa() {
        sesion("ana", "Ana", "López");
        RutasEntity ruta = new RutasEntity();
        ruta.setId(ID_RUTA);
        ruta.setNumero("RP-05");
        ruta.setNombre("Ruta Poniente");
        when(rutasRepository.findById(ID_RUTA)).thenReturn(Optional.of(ruta));
        when(tiposClientesRepository.findById(ID_TIPO)).thenReturn(Optional.of(tipo));
        simularSave();

        ClienteResponseDTO r = service.create(request("Abarrotes Lupita", ID_RUTA,
                OrigenRegistroCliente.LIQUIDACION, true));

        assertEquals(OrigenRegistroCliente.LIQUIDACION, r.getOrigenRegistro());
        assertTrue(r.isRegistroIncompleto());
        verify(notificacionService).crearClientePorCompletar(r.getId(), "Abarrotes Lupita", "RP-05", "Ana López");
    }

    @Test
    void desdeLiquidacionSinMarcaQuedaIncompletoDeTodosModos() {
        when(tiposClientesRepository.findById(ID_TIPO)).thenReturn(Optional.of(tipo));
        simularSave();

        ClienteResponseDTO r = service.create(request("Tienda", null, OrigenRegistroCliente.LIQUIDACION, null));

        assertTrue(r.isRegistroIncompleto());
        // Sin ruta ni sesión el aviso sale igual, sin esos datos.
        verify(notificacionService).crearClientePorCompletar(r.getId(), "Tienda", null, null);
    }

    @Test
    void altaNormalEsCatalogoYNoAvisa() {
        when(tiposClientesRepository.findById(ID_TIPO)).thenReturn(Optional.of(tipo));
        simularSave();

        ClienteResponseDTO r = service.create(request("Tienda", null, null, null));

        assertEquals(OrigenRegistroCliente.CATALOGO, r.getOrigenRegistro());
        assertFalse(r.isRegistroIncompleto());
        verify(notificacionService, never()).crearClientePorCompletar(any(), anyString(), any(), any());
    }

    @Test
    void siFallaElAvisoElClienteQuedaCreado() {
        when(tiposClientesRepository.findById(ID_TIPO)).thenReturn(Optional.of(tipo));
        simularSave();
        when(notificacionService.crearClientePorCompletar(any(), anyString(), any(), any()))
                .thenThrow(new IllegalStateException("sin tabla"));

        ClienteResponseDTO r = service.create(request("Tienda", null, OrigenRegistroCliente.LIQUIDACION, true));

        assertTrue(r.isRegistroIncompleto());
    }

    @Test
    void putApagaLaMarcaYNoCambiaElOrigen() {
        sesion("ana", "Ana", "López");
        ClienteEntity existente = existente();
        when(repository.findById(existente.getId())).thenReturn(Optional.of(existente));
        when(tiposClientesRepository.findById(ID_TIPO)).thenReturn(Optional.of(tipo));
        simularSave();

        ClienteResponseDTO r = service.update(existente.getId(),
                request("Tienda", null, OrigenRegistroCliente.CATALOGO, false));

        assertEquals(OrigenRegistroCliente.LIQUIDACION, r.getOrigenRegistro());
        assertFalse(r.isRegistroIncompleto());
        verify(notificacionService, never()).crearClientePorCompletar(any(), anyString(), any(), any());
    }

    @Test
    void putSinMarcaLaConserva() {
        ClienteEntity existente = existente();
        when(repository.findById(existente.getId())).thenReturn(Optional.of(existente));
        when(tiposClientesRepository.findById(ID_TIPO)).thenReturn(Optional.of(tipo));
        simularSave();

        ClienteResponseDTO r = service.update(existente.getId(), request("Tienda", null, null, null));

        assertTrue(r.isRegistroIncompleto());
    }

    @Test
    @SuppressWarnings("unchecked")
    void paginaAceptaElFiltroRegistroIncompleto() {
        ClienteEntity existente = existente();
        Page<ClienteEntity> pagina = new PageImpl<>(List.of(existente));
        when(repository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(pagina);

        PageResponse<ClienteResponseDTO> r = service.getPage(Map.of("registroIncompleto", "true"));
        service.getPage(Map.of("filter_registroIncompleto", "true"));

        assertEquals(1, r.items().size());
        assertTrue(r.items().get(0).isRegistroIncompleto());
        assertEquals(OrigenRegistroCliente.LIQUIDACION, r.items().get(0).getOrigenRegistro());
    }

    @Test
    void nombresDeRutaYUsuario() {
        RutasEntity soloNombre = new RutasEntity();
        soloNombre.setNombre(" Centro ");
        assertEquals("Centro", ClienteService.nombreRuta(soloNombre));
        assertNull(ClienteService.nombreRuta(null));

        EmpleadosEntity sinNombre = new EmpleadosEntity();
        sinNombre.setNombreUsuario("ana.l");
        assertEquals("ana.l", ClienteService.nombreUsuario(sinNombre));
        assertNull(ClienteService.nombreUsuario(null));
    }

    // --- utilidades ---

    private void simularSave() {
        when(repository.save(any(ClienteEntity.class))).thenAnswer(inv -> {
            ClienteEntity c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(UUID.randomUUID());
            }
            return c;
        });
    }

    private static ClienteEntity existente() {
        ClienteEntity c = new ClienteEntity();
        c.setId(UUID.randomUUID());
        c.setNombreComercial("Tienda");
        c.setOrigenRegistro(OrigenRegistroCliente.LIQUIDACION);
        c.setRegistroIncompleto(true);
        return c;
    }

    private static ClienteRequestDTO request(String nombre, UUID idRuta,
                                             OrigenRegistroCliente origen, Boolean incompleto) {
        return new ClienteRequestDTO(nombre, ID_TIPO, TipoPago.CONTADO.name(), 0L, FECHA,
                null, null, idRuta, null, null, null, origen, incompleto, null);
    }

    private static void sesion(String usuario, String nombre, String apellido) {
        EmpleadosEntity empleado = new EmpleadosEntity();
        empleado.setNombreUsuario(usuario);
        empleado.setNombre(nombre);
        empleado.setPrimerApellido(apellido);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(empleado, null, List.of()));
    }
}
