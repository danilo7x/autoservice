package br.ufrn.imd.autoservice.persistencia;

import br.ufrn.imd.autoservice.modelo.Cliente;
import br.ufrn.imd.autoservice.modelo.LembreteCliente;
import br.ufrn.imd.autoservice.modelo.Mecanico;
import br.ufrn.imd.autoservice.modelo.OrdemServico;
import br.ufrn.imd.autoservice.modelo.Pagamento;
import br.ufrn.imd.autoservice.modelo.PagamentoCartao;
import br.ufrn.imd.autoservice.modelo.PagamentoPix;
import br.ufrn.imd.autoservice.modelo.Peca;
import br.ufrn.imd.autoservice.modelo.Servico;
import br.ufrn.imd.autoservice.modelo.SolicitacaoCompra;
import br.ufrn.imd.autoservice.modelo.Usuario;
import br.ufrn.imd.autoservice.modelo.Veiculo;
import br.ufrn.imd.autoservice.modelo.enums.Perfil;
import br.ufrn.imd.autoservice.modelo.enums.TipoVeiculo;
import br.ufrn.imd.autoservice.modelo.enums.Especialidade;
import br.ufrn.imd.autoservice.modelo.enums.StatusLembrete;
import br.ufrn.imd.autoservice.modelo.enums.StatusSolicitacao;
import br.ufrn.imd.autoservice.modelo.enums.TipoLembrete;
import br.ufrn.imd.autoservice.seguranca.Sessao;
import br.ufrn.imd.autoservice.servico.Contexto;
import br.ufrn.imd.autoservice.servico.ServicoCompras;
import br.ufrn.imd.autoservice.servico.ServicoRelacionamento;
import br.ufrn.imd.autoservice.util.Relogio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * Base de demonstração criada na primeira execução. Tem cerca de 11 meses de atendimentos
 * (que alimentam as recomendações, os alertas de óleo e os contatos com clientes) e cinco OS
 * em andamento, uma em cada etapa do quadro. Tudo passa pelas mesmas regras do domínio.
 */
public final class DadosIniciais {

    private record Visita(Veiculo veiculo, int diasAtras, int km, String problema, Mecanico mecanico,
                          boolean cartao, Servico[] servicos, Object[] pecas) {
    }

    private DadosIniciais() {
    }

    public static void popular(BancoDeDados banco) {
        LocalDate hoje = Relogio.hoje();
        LocalDateTime agora = Relogio.agora();
        Contexto ctx = new Contexto(banco, null, new Sessao());
        ServicoRelacionamento relacionamento = new ServicoRelacionamento(ctx);

        // ---------------------------------------------------------------- usuários
        Usuario gerente = new Usuario("Marina Duarte", "gerente", "gerente123", Perfil.GERENTE);
        Usuario atendente = new Usuario("Lucas Ferreira", "atendente", "atendente123", Perfil.ATENDENTE);
        Mecanico joao = new Mecanico("João Batista", "joao", "mecanico123",
                EnumSet.of(Especialidade.MOTOR, Especialidade.SUSPENSAO_FREIOS), false, 3);
        Mecanico rita = new Mecanico("Rita Moura", "rita", "mecanico123",
                EnumSet.of(Especialidade.MOTOR, Especialidade.ELETRICA), true, 2);
        banco.getUsuarios().salvar(gerente);
        banco.getUsuarios().salvar(atendente);
        banco.getUsuarios().salvar(joao);
        banco.getUsuarios().salvar(rita);

        // ---------------------------------------------------------------- clientes e veículos
        Cliente carlos = cliente(banco, "Carlos Almeida", "529.982.247-25", "84991234567", "carlos.almeida@email.com");
        Cliente fernanda = cliente(banco, "Fernanda Lima", "111.444.777-35", "84987651234", "fernanda.lima@email.com");
        Cliente jose = cliente(banco, "José Ribamar Costa", "390.533.447-05", "84996543210", "");
        Cliente patricia = cliente(banco, "Patrícia Nogueira", "526.018.159-06", "84998127733", "patricia.n@email.com");
        Cliente ricardo = cliente(banco, "Ricardo Tavares", "083.016.613-05", "84988014422", "ricardo.tavares@email.com");
        Cliente beatriz = cliente(banco, "Beatriz Santana", "186.091.390-34", "84999650011", "bia.santana@email.com");
        Cliente eduardo = cliente(banco, "Eduardo Pires", "996.030.824-30", "84991478520", "");
        Cliente juliana = cliente(banco, "Juliana Rocha", "628.194.821-12", "84986325874", "juliana.rocha@email.com");
        Cliente marcos = cliente(banco, "Marcos Dantas", "993.518.190-19", "84994561230", "marcos@transdantas.com");

        Veiculo argo = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "RNA1B23", "Fiat", "Argo Drive 1.3", 2021, 38_400, 30_000, carlos));
        Veiculo xc40 = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "SFZ2E41", "Volvo", "XC40 T5", 2022, 24_000, 14_000, fernanda));
        Veiculo cg = veiculo(banco, new Veiculo(TipoVeiculo.MOTO, "QGB4C56", "Honda", "CG 160 Fan", 2022, 18_500, 15_000, fernanda));
        Veiculo atego = veiculo(banco, new Veiculo(TipoVeiculo.CAMINHAO, "OJX7D89", "Mercedes-Benz", "Atego 2430", 2019, 160_000, 140_000, jose));
        Veiculo hb20 = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "QXA3F12", "Hyundai", "HB20 1.0", 2020, 41_000, 35_000, patricia));
        Veiculo corolla = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "RQT5G67", "Toyota", "Corolla XEi 2.0", 2021, 62_000, 52_000, ricardo));
        Veiculo mt07 = veiculo(banco, new Veiculo(TipoVeiculo.MOTO, "SGB8H90", "Yamaha", "MT-07", 2023, 12_000, 6_000, beatriz));
        Veiculo gol = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "OKH2J34", "Volkswagen", "Gol 1.6", 2016, 95_500, 88_000, eduardo));
        Veiculo renegade = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "RNB6K78", "Jeep", "Renegade Longitude", 2021, 30_000, 20_000, juliana));
        Veiculo delivery = veiculo(banco, new Veiculo(TipoVeiculo.CAMINHAO, "QPZ9L01", "Volkswagen", "Delivery 11.180", 2020, 88_000, 70_000, marcos));

        // clientes de passagem, atendidos nas últimas semanas
        Veiculo onix = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "RPA4C21", "Chevrolet", "Onix LT 1.0", 2022, 52_000, 42_500,
                cliente(banco, "Ana Clara Souza", "266.473.782-19", "84991302040", "anaclara@email.com")));
        Veiculo kwid = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "QYB7D32", "Renault", "Kwid Zen", 2021, 33_000, 30_000,
                cliente(banco, "Rafael Medeiros", "883.005.961-78", "84998441122", "")));
        Veiculo toro = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "SAC2E43", "Fiat", "Toro Volcano", 2022, 61_000, 55_000,
                cliente(banco, "Luciana Freitas", "233.066.970-44", "84987776655", "lu.freitas@email.com")));
        Veiculo civic = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "RRD5F54", "Honda", "Civic EXL", 2019, 80_500, 72_000,
                cliente(banco, "Thiago Barbosa", "587.150.211-30", "84996012345", "")));
        Veiculo kicks = veiculo(banco, new Veiculo(TipoVeiculo.CARRO, "QSE8G65", "Nissan", "Kicks SV", 2023, 45_000, 36_000,
                cliente(banco, "Camila Arruda", "072.856.722-97", "84993214567", "camila.arruda@email.com")));
        Veiculo biz = veiculo(banco, new Veiculo(TipoVeiculo.MOTO, "RTF3H76", "Honda", "Biz 125", 2022, 9_800, 6_000,
                cliente(banco, "Paulo Henrique Lima", "073.133.911-88", "84985550909", "")));

        // ---------------------------------------------------------------- estoque (categoria e fornecedor)
        Peca oleo = peca(banco, "OLE-5W30", "Óleo 5W30 sintético (litro)", "45.90", 12, "Lubrificantes", "Distribuidora Lubrifica");
        Peca oleoDiesel = peca(banco, "OLE-15W40", "Óleo diesel 15W40 (litro)", "39.90", 15, "Lubrificantes", "Distribuidora Lubrifica");
        Peca filtroOleo = peca(banco, "FIL-OLEO", "Filtro de óleo", "38.00", 5, "Filtros", "Filtros Nordeste");
        Peca filtroAr = peca(banco, "FIL-AR", "Filtro de ar do motor", "59.90", 3, "Filtros", "Filtros Nordeste");
        Peca filtroCabine = peca(banco, "FIL-CAB", "Filtro de cabine", "49.90", 3, "Filtros", "Filtros Nordeste");
        Peca pastilha = peca(banco, "PAS-DIANT", "Pastilhas de freio dianteiras (jogo)", "189.90", 4, "Freios", "Freios Potiguar");
        Peca disco = peca(banco, "DIS-FREIO", "Discos de freio dianteiros (par)", "329.00", 2, "Freios", "Freios Potiguar");
        Peca fluido = peca(banco, "FLU-DOT4", "Fluido de freio DOT 4 (500 ml)", "34.90", 3, "Freios", "Freios Potiguar");
        Peca bateria = peca(banco, "BAT-60AH", "Bateria 60 Ah", "529.00", 2, "Elétrica", "Elétrica Natal");
        Peca lampada = peca(banco, "LAM-H4", "Lâmpada H4 12V", "32.00", 5, "Elétrica", "Elétrica Natal");
        Peca correia = peca(banco, "KIT-CORR", "Kit correia dentada + tensor", "349.00", 2, "Motor", "AutoPeças Central");
        Peca parafuso = peca(banco, "PAR-RODA", "Parafuso de roda (unidade)", "6.50", 10, "Fixação", "AutoPeças Central");
        Peca palheta = peca(banco, "PAL-LIMP", "Palhetas do limpador (par)", "79.90", 2, "Acessórios", "AutoPeças Central");

        // ---------------------------------------------------------------- catálogo (com prazo de retorno)
        Servico revisao = servico(banco, "REV01", "Revisão preventiva completa", "220.00", Especialidade.GERAL, true, true, 365, "a revisão anual");
        Servico trocaOleo = servico(banco, "OLE01", "Troca de óleo e filtro", "80.00", Especialidade.GERAL, false, true, 0, "");
        Servico pastilhas = servico(banco, "FRE01", "Troca de pastilhas de freio", "150.00", Especialidade.SUSPENSAO_FREIOS, false, false, 365, "uma inspeção dos freios");
        Servico fluidoFreio = servico(banco, "FLU01", "Troca de fluido de freio", "90.00", Especialidade.SUSPENSAO_FREIOS, false, false, 0, "");
        Servico alinhamento = servico(banco, "ALI01", "Alinhamento e balanceamento", "120.00", Especialidade.SUSPENSAO_FREIOS, false, false, 180, "um novo alinhamento com rodízio dos pneus");
        Servico suspensao = servico(banco, "SUS01", "Revisão da suspensão", "160.00", Especialidade.SUSPENSAO_FREIOS, false, false, 365, "a revisão da suspensão");
        Servico eletrica = servico(banco, "ELE01", "Diagnóstico e reparo elétrico", "220.00", Especialidade.ELETRICA, false, false, 0, "");
        Servico trocaBateria = servico(banco, "BAT01", "Troca de bateria", "60.00", Especialidade.ELETRICA, false, false, 0, "");
        Servico trocaCorreia = servico(banco, "MOT01", "Troca de correia dentada", "380.00", Especialidade.MOTOR, false, false, 0, "");
        servico(banco, "DIA01", "Diagnóstico com scanner", "90.00", Especialidade.GERAL, false, false, 0, "");
        Servico higienizacao = servico(banco, "HIG01", "Higienização do ar-condicionado", "140.00", Especialidade.GERAL, false, false, 180, "uma nova higienização do ar-condicionado");

        // ---------------------------------------------------------------- histórico (11 meses)
        List<Visita> visitas = new ArrayList<>(List.of(
                new Visita(argo, 335, 38_400, "Revisão dos 40 mil km", joao, true,
                        s(revisao, alinhamento, higienizacao), p(oleo, 4, filtroOleo, 1, filtroAr, 1, filtroCabine, 1)),
                new Visita(argo, 30, 47_900, "Freio fazendo barulho", joao, true,
                        s(pastilhas, fluidoFreio), p(pastilha, 1, fluido, 1)),
                new Visita(xc40, 200, 24_000, "Revisão de rotina", joao, true,
                        s(revisao, alinhamento, higienizacao), p(oleo, 5, filtroOleo, 1, filtroCabine, 1)),
                new Visita(xc40, 60, 30_500, "Carro não dava partida", rita, false,
                        s(eletrica, trocaBateria), p(bateria, 1)),
                new Visita(cg, 150, 18_500, "Óleo e freio", joao, false,
                        s(trocaOleo, pastilhas, fluidoFreio), p(oleo, 1, pastilha, 1, fluido, 1)),
                new Visita(atego, 210, 160_000, "Revisão da frota", rita, true,
                        s(revisao), p(oleoDiesel, 28, filtroOleo, 2)),
                new Visita(atego, 95, 171_000, "Falha elétrica no painel", rita, true,
                        s(eletrica, trocaBateria), p(bateria, 2)),
                new Visita(hb20, 190, 41_000, "Barulho na suspensão", joao, false,
                        s(alinhamento, suspensao), p()),
                new Visita(hb20, 100, 45_200, "Troca de óleo", joao, false,
                        s(trocaOleo), p(oleo, 4, filtroOleo, 1)),
                new Visita(corolla, 260, 62_000, "Revisão dos 60 mil km", joao, true,
                        s(revisao, alinhamento), p(oleo, 4, filtroOleo, 1, filtroAr, 1)),
                new Visita(corolla, 120, 66_500, "Pedal de freio baixo", joao, true,
                        s(pastilhas, fluidoFreio, alinhamento), p(pastilha, 1, fluido, 1)),
                new Visita(mt07, 70, 12_000, "Óleo e freios", joao, false,
                        s(trocaOleo, pastilhas, fluidoFreio), p(oleo, 3, pastilha, 1, fluido, 1)),
                new Visita(gol, 150, 95_500, "Freio e direção puxando", joao, false,
                        s(pastilhas, alinhamento), p(pastilha, 1)),
                new Visita(gol, 40, 98_000, "Bateria descarregando", rita, false,
                        s(eletrica, trocaBateria), p(bateria, 1)),
                new Visita(renegade, 230, 30_000, "Revisão dos 30 mil km", joao, true,
                        s(revisao, higienizacao, alinhamento), p(oleo, 4, filtroOleo, 1, filtroCabine, 1)),
                new Visita(renegade, 15, 37_800, "Farol queimado e luz de alerta", rita, false,
                        s(eletrica), p(lampada, 2)),
                new Visita(delivery, 50, 88_000, "Revisão periódica", rita, true,
                        s(revisao), p(oleoDiesel, 16, filtroOleo, 1)),
                new Visita(onix, 27, 52_000, "Revisão dos 50 mil km", joao, true,
                        s(revisao, alinhamento), p(oleo, 4, filtroOleo, 1, filtroAr, 1)),
                new Visita(kwid, 24, 33_000, "Freio rangendo", joao, true,
                        s(pastilhas, fluidoFreio), p(pastilha, 1, fluido, 1)),
                new Visita(toro, 22, 61_000, "Não liga de manhã", rita, true,
                        s(eletrica, trocaBateria), p(bateria, 1)),
                new Visita(civic, 20, 80_500, "Troca de óleo e direção puxando", joao, false,
                        s(trocaOleo, alinhamento), p(oleo, 4, filtroOleo, 1)),
                new Visita(kicks, 18, 45_000, "Revisão e ar com cheiro ruim", joao, true,
                        s(revisao, higienizacao, alinhamento), p(oleo, 4, filtroOleo, 1, filtroCabine, 1)),
                new Visita(biz, 12, 9_800, "Óleo e freio traseiro", joao, false,
                        s(trocaOleo, pastilhas, fluidoFreio), p(oleo, 1, pastilha, 1, fluido, 1))));
        visitas.sort(Comparator.comparingInt(Visita::diasAtras).reversed());
        for (Visita v : visitas) {
            atender(banco, relacionamento, v, atendente, agora);
        }

        // contatos antigos já feitos pela equipe (histórico de relacionamento)
        for (LembreteCliente lembrete : banco.getLembretes().buscar(l -> l.getStatus() == StatusLembrete.PENDENTE)) {
            boolean posVendaAntigo = lembrete.getTipo() == TipoLembrete.POS_VENDA && lembrete.getDataPrevista().isBefore(hoje.minusDays(10));
            boolean retornoAntigo = lembrete.getTipo() == TipoLembrete.RETORNO_SERVICO && lembrete.getDataPrevista().isBefore(hoje.minusDays(45));
            if (posVendaAntigo) {
                lembrete.registrarContato(atendente, lembrete.getDataPrevista().atTime(10, 0), "Cliente satisfeito com o serviço.");
            } else if (retornoAntigo) {
                lembrete.registrarContato(atendente, lembrete.getDataPrevista().atTime(10, 0), "Cliente avisado; vai agendar quando puder.");
            }
        }

        // pedido de reposição já concluído no passado
        SolicitacaoCompra antigo = banco.getCompras().salvar(new SolicitacaoCompra(oleo, 24, true,
                "Estoque 12 chegou ao mínimo de 12", agora.minusDays(25)));
        antigo.encomendar(gerente, agora.minusDays(24));
        antigo.receber(gerente, agora.minusDays(21));

        // contagem de inventário: deixa o estoque nos níveis da demonstração
        ajustar(oleo, 36);
        ajustar(oleoDiesel, 30);
        ajustar(filtroOleo, 14);
        ajustar(filtroAr, 9);
        ajustar(filtroCabine, 7);
        ajustar(pastilha, 4);
        ajustar(disco, 3);
        ajustar(fluido, 6);
        ajustar(bateria, 1);
        ajustar(lampada, 20);
        ajustar(correia, 0);
        ajustar(parafuso, 12);
        ajustar(palheta, 6);

        // ---------------------------------------------------------------- OS em andamento (uma por etapa)
        OrdemServico orcada = abrir(banco, cg, 21_350, "Freio dianteiro chiando", atendente, agora);
        orcada.adicionarServico(pastilhas);
        orcada.adicionarPeca(pastilha, 1);
        orcada.emitirOrcamento(atendente, agora);

        OrdemServico aprovada = abrir(banco, atego, 182_400, "Ruído na correia e perda de potência", atendente, agora);
        aprovada.adicionarServico(trocaCorreia);
        aprovada.adicionarPeca(correia, 1);
        aprovada.emitirOrcamento(atendente, agora);
        aprovada.aprovarOrcamento(atendente, agora);
        aprovada.atribuirMecanico(rita, atendente, agora);

        OrdemServico aberta = abrir(banco, hb20, 49_900, "Vibração no volante e um parafuso de roda espanado", atendente, agora);
        aberta.adicionarServico(alinhamento);
        aberta.adicionarPeca(parafuso, 4);

        OrdemServico emExecucao = abrir(banco, delivery, 90_800, "Luz da bateria acesa no painel", atendente, agora);
        emExecucao.adicionarServico(eletrica);
        emExecucao.emitirOrcamento(atendente, agora);
        emExecucao.aprovarOrcamento(atendente, agora);
        emExecucao.atribuirMecanico(rita, atendente, agora);
        emExecucao.iniciarExecucao(rita, agora);

        OrdemServico concluida = abrir(banco, gol, 99_200, "Volante puxando para a direita", atendente, agora);
        concluida.adicionarServico(alinhamento);
        concluida.emitirOrcamento(atendente, agora);
        concluida.aprovarOrcamento(atendente, agora);
        concluida.atribuirMecanico(joao, atendente, agora);
        concluida.iniciarExecucao(joao, agora);
        concluida.concluir(joao, agora, "Alinhamento e balanceamento feitos; pneus em bom estado.");

        // ---------------------------------------------------------------- regras automáticas
        new ServicoCompras(ctx).verificarReposicao();
        banco.getCompras().buscar(s -> s.getPeca() == bateria && s.getStatus() == StatusSolicitacao.ABERTA)
                .forEach(s -> s.encomendar(gerente, agora.minusDays(2)));
        relacionamento.atualizarAlertasOleo();
    }

    private static void atender(BancoDeDados banco, ServicoRelacionamento relacionamento, Visita v, Usuario atendente,
                                LocalDateTime agora) {
        LocalDateTime inicio = agora.minusDays(v.diasAtras()).withHour(8).withMinute(30);
        OrdemServico os = abrir(banco, v.veiculo(), v.km(), v.problema(), atendente, inicio);
        for (Servico s : v.servicos()) {
            os.adicionarServico(s);
        }
        for (int i = 0; i < v.pecas().length; i += 2) {
            os.adicionarPeca((Peca) v.pecas()[i], (Integer) v.pecas()[i + 1]);
        }
        os.emitirOrcamento(atendente, inicio.plusMinutes(40));
        os.aprovarOrcamento(atendente, inicio.plusHours(1));
        os.atribuirMecanico(v.mecanico(), atendente, inicio.plusHours(1));
        os.iniciarExecucao(v.mecanico(), inicio.plusHours(1));
        os.concluir(v.mecanico(), inicio.plusHours(5), "Serviço realizado conforme o orçamento.");
        boolean parcela = v.cartao() && os.getValorTotal().compareTo(new BigDecimal("150")) >= 0;
        Pagamento pagamento = parcela ? new PagamentoCartao(os.getValorTotal(), 3, "Visa") : new PagamentoPix(os.getValorTotal());
        os.registrarPagamento(pagamento, atendente, inicio.plusHours(6));
        os.entregar(atendente, inicio.plusHours(6));
        relacionamento.registrarEntrega(os, inicio.toLocalDate());
    }

    private static OrdemServico abrir(BancoDeDados banco, Veiculo veiculo, int km, String problema, Usuario atendente,
                                      LocalDateTime quando) {
        return banco.getOrdens().salvar(new OrdemServico(veiculo, km, problema, atendente, quando));
    }

    private static Servico[] s(Servico... servicos) {
        return servicos;
    }

    private static Object[] p(Object... pecasEQuantidades) {
        return pecasEQuantidades;
    }

    private static Cliente cliente(BancoDeDados banco, String nome, String cpf, String telefone, String email) {
        return banco.getClientes().salvar(new Cliente(nome, cpf, telefone, email));
    }

    private static <T extends Veiculo> T veiculo(BancoDeDados banco, T veiculo) {
        veiculo.getProprietario().adicionarVeiculo(veiculo);
        banco.getVeiculos().salvar(veiculo);
        return veiculo;
    }

    private static Peca peca(BancoDeDados banco, String codigo, String descricao, String preco, int minimo,
                             String categoria, String fornecedor) {
        return banco.getPecas().salvar(new Peca(codigo, descricao, new BigDecimal(preco), 200, minimo, categoria, fornecedor));
    }

    private static Servico servico(BancoDeDados banco, String codigo, String descricao, String preco, Especialidade especialidade,
                                   boolean revisao, boolean trocaOleo, int diasRetorno, String motivo) {
        return banco.getServicos().salvar(new Servico(codigo, descricao, new BigDecimal(preco), especialidade, revisao,
                trocaOleo, diasRetorno, motivo));
    }

    private static void ajustar(Peca peca, int quantidade) {
        peca.ajustarInventario(quantidade);
    }
}
