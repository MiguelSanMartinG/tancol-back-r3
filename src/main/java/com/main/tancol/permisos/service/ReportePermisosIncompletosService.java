package com.main.tancol.permisos.service;

import com.main.tancol.empleados.repositories.EmpleadosRepository;
import com.main.tancol.permisos.dto.response.PermisoIncompletoDTO;
import com.main.tancol.permisos.entities.ProfileEntity;
import com.main.tancol.permisos.repositories.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reporte para revisar los roles antes de activar los permisos por acción en un módulo (buzón 21).
 *
 * <p>Las tablas no guardan quién creó o editó cada registro ({@code BaseEntity} solo tiene fechas), así que no se puede
 * saber con certeza qué rol «de solo ver» ha capturado. En su lugar se listan los perfiles con algún permiso en el
 * módulo a los que les falta registrar, editar o eliminar, con cuántos empleados activos tiene el rol: son los que
 * perderían esa acción al activar la regla.
 */
@Service
@RequiredArgsConstructor
public class ReportePermisosIncompletosService {

    private final ProfileRepository profileRepository;
    private final EmpleadosRepository empleadosRepository;

    @Transactional(readOnly = true)
    public List<PermisoIncompletoDTO> generar() {
        Map<Long, Long> activosPorRol = new HashMap<>();
        for (Object[] fila : empleadosRepository.contarActivosPorRol()) {
            activosPorRol.put(((Number) fila[0]).longValue(), ((Number) fila[1]).longValue());
        }
        return armar(profileRepository.findVigentesConRolYModulo(), activosPorRol);
    }

    /** Arma el reporte con los perfiles vigentes y los empleados activos por rol. Sin base de datos. */
    static List<PermisoIncompletoDTO> armar(List<ProfileEntity> perfiles, Map<Long, Long> activosPorRol) {
        List<PermisoIncompletoDTO> filas = new ArrayList<>();
        for (ProfileEntity p : perfiles) {
            if (p == null || p.getRole() == null || p.getModule() == null) {
                continue;
            }
            boolean algunPermiso = p.isCanRead() || p.isCanWrite() || p.isCanUpdate() || p.isCanDelete();
            List<String> falta = new ArrayList<>();
            if (!p.isCanWrite()) falta.add("registrar");
            if (!p.isCanUpdate()) falta.add("editar");
            if (!p.isCanDelete()) falta.add("eliminar");
            if (!algunPermiso || falta.isEmpty()) {
                continue;
            }
            Long rolId = p.getRole().getId();
            filas.add(new PermisoIncompletoDTO(
                    rolId,
                    p.getRole().getName(),
                    p.getModule().getId(),
                    p.getModule().getName(),
                    p.getModule().getRutaModulo(),
                    p.isCanRead(),
                    p.isCanWrite(),
                    p.isCanUpdate(),
                    p.isCanDelete(),
                    List.copyOf(falta),
                    activosPorRol.getOrDefault(rolId, 0L)));
        }
        filas.sort(Comparator.comparingLong(PermisoIncompletoDTO::empleadosActivos).reversed()
                .thenComparing(PermisoIncompletoDTO::rol, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(PermisoIncompletoDTO::modulo, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return filas;
    }
}
