package com.panol.demo.controller;

import com.panol.demo.model.MovimientoStock;
import com.panol.demo.model.Producto;
import com.panol.demo.repository.MovimientoStockRepository;
import com.panol.demo.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

@RestController
@RequestMapping("/api/inventario")
@RequiredArgsConstructor
public class ExcelController {

    private final ProductoRepository productoRepository;
    private final MovimientoStockRepository movimientoRepository;

    @GetMapping("/excel")
    public ResponseEntity<byte[]> descargarExcel() throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            // Estilo para encabezados en negrita
            CellStyle headerStyle = workbook.createCellStyle();
            Font font = workbook.createFont();
            font.setBold(true);
            headerStyle.setFont(font);

            // --- HOJA 1: STOCK ACTUAL ---
            Sheet sheetStock = workbook.createSheet("Stock Actual");
            String[] colsStock = {"ID", "Material / Producto", "Unidad", "Stock Disponible", "Estado"};
            Row headerStock = sheetStock.createRow(0);
            for (int i = 0; i < colsStock.length; i++) {
                Cell cell = headerStock.createCell(i);
                cell.setCellValue(colsStock[i]);
                cell.setCellStyle(headerStyle);
            }

            List<Producto> productos = productoRepository.findAll();
            int rowIdx = 1;
            for (Producto p : productos) {
                Row row = sheetStock.createRow(rowIdx++);
                row.createCell(0).setCellValue(p.getId() != null ? p.getId() : 0);
                row.createCell(1).setCellValue(p.getNombre().toUpperCase());
                row.createCell(2).setCellValue(p.getUnidad());
                row.createCell(3).setCellValue(p.getStockActual());
                row.createCell(4).setCellValue(p.getStockActual() <= 5 ? "⚠️ REPONER" : "✅ OK");
            }
            for (int i = 0; i < colsStock.length; i++) {
                sheetStock.autoSizeColumn(i);
            }

            // --- HOJA 2: HISTORIAL DE MOVIMIENTOS ---
            Sheet sheetMov = workbook.createSheet("Historial Movimientos");
            String[] colsMov = {"Fecha y Hora", "Tipo", "Material", "Cantidad", "Destino / Obra"};
            Row headerMov = sheetMov.createRow(0);
            for (int i = 0; i < colsMov.length; i++) {
                Cell cell = headerMov.createCell(i);
                cell.setCellValue(colsMov[i]);
                cell.setCellStyle(headerStyle);
            }

            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
            List<MovimientoStock> movimientos = movimientoRepository.findAll();
            int movIdx = 1;
            for (MovimientoStock m : movimientos) {
                Row row = sheetMov.createRow(movIdx++);
                row.createCell(0).setCellValue(m.getFecha() != null ? m.getFecha().format(fmt) : "-");
                row.createCell(1).setCellValue(m.getTipo().name());
                row.createCell(2).setCellValue(m.getProducto().getNombre().toUpperCase());
                row.createCell(3).setCellValue(m.getCantidad());
                row.createCell(4).setCellValue(m.getDestino() != null ? m.getDestino() : "-");
            }
            for (int i = 0; i < colsMov.length; i++) {
                sheetMov.autoSizeColumn(i);
            }

            workbook.write(out);

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Inventario_Panol.xlsx")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(out.toByteArray());
        }
    }
}
