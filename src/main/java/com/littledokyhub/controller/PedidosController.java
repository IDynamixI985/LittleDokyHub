package com.littledokyhub.controller;

import com.littledokyhub.service.CompraService;
import com.littledokyhub.service.PedidoService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class PedidosController {
    private final PedidoService pedidos;
    private final CompraService compras;

    public PedidosController(PedidoService pedidos, CompraService compras) {
        this.pedidos = pedidos;
        this.compras = compras;
    }

    @GetMapping("/pedidos")
    String historial(Principal usuario, Model model) {
        model.addAttribute("pedidos", pedidos.listarPorEmail(usuario.getName()));
        return "shop/historial";
    }

    @GetMapping("/administracion/pedidos")
    String administracion(Model model) {
        model.addAttribute("pedidos", pedidos.listar());
        return "admin/pedidos";
    }

    @GetMapping("/administracion/pedidos/{id}")
    String detalleAdministrativo(@PathVariable int id, Model model) {
        var vista = compras.consultarPedidoAdministrativo(id);
        model.addAttribute("pedido", vista.pedido());
        model.addAttribute("detalles", vista.detalles());
        model.addAttribute("entrega", vista.entrega());
        return "admin/detalle-pedido";
    }
}
