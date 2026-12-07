package pe.edu.restaurante.backend_restaurante.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class CajaDatos {
    private CajaDatos() {}
    public record Apertura(String nombre, BigDecimal fondo) {}
    public record Cierre(long turno, BigDecimal contado, String nota,BigDecimal esperado) {}
    public record NuevoMovimiento(long turno,String tipo,BigDecimal monto,String motivo) {}
    public record Totales(long operaciones,BigDecimal total,BigDecimal efectivo,BigDecimal electronico,
            BigDecimal pruebas,BigDecimal efectivoPruebas,BigDecimal ingresos,BigDecimal retiros) {
        public BigDecimal esperado(BigDecimal fondo) { return fondo.add(efectivo).add(ingresos).subtract(retiros); }
    }
    public record Turno(long id,String nombre,String estado,LocalDateTime apertura,LocalDateTime cierre,
            BigDecimal fondo,String abiertoPor,String cerradoPor,BigDecimal contado,BigDecimal esperado,
            BigDecimal diferencia,String nota,Totales totales) {}
    public record Movimiento(long id,String tipo,BigDecimal monto,String motivo,String usuario,LocalDateTime fecha) {}
    public record Pendiente(int idpedido,String estado,BigDecimal monto,BigDecimal efectivo) {}
    public record Estado(Turno turno,List<Turno> historial,List<Movimiento> movimientos,List<Pendiente> pendientes) {}
    public record Dia(String fecha,long operaciones,BigDecimal total) {}
    public record Medio(String nombre,long operaciones,BigDecimal monto) {}
    public record Producto(String nombre,long cantidad,BigDecimal importe) {}
    public record Estadisticas(String desde,String hasta,boolean incluyePruebas,long operaciones,BigDecimal total,
            BigDecimal ticketPromedio,List<Dia> dias,List<Medio> medios,List<Producto> productos) {}
}
