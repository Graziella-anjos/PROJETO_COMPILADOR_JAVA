import java.util.ArrayList;
import java.util.List;

/** Parser descendente recursivo para a gramática BNF MiniJava-PT. */
public class AnalisadorSintatico {
    private final List<Token> tokens;
    private int posicao;

    public AnalisadorSintatico(List<Token> tokens) {
        if (tokens == null || tokens.isEmpty()) throw new IllegalArgumentException("A lista de tokens não pode ser vazia.");
        this.tokens = tokens;
    }

    public NoAST analisar() {
        if (tokens.get(tokens.size() - 1).getTipo() != TipoToken.EOF) {
            throw new IllegalArgumentException("A lista de tokens deve terminar com EOF.");
        }
        NoAST programa = programa();
        exigir(TipoToken.EOF, "fim do arquivo");
        return programa;
    }

    private NoAST programa() {
        exigirLexema("classe"); Token nome = exigir(TipoToken.IDENTIFICADOR, "identificador da classe");
        exigir(TipoToken.ABRE_CHAVE, "'{'"); exigirLexema("principal");
        exigir(TipoToken.ABRE_PARENTESE, "'('"); exigir(TipoToken.FECHA_PARENTESE, "')'");
        NoAST bloco = bloco(); exigir(TipoToken.FECHA_CHAVE, "'}'");
        return new NoAST("Programa " + nome.getLexema(), List.of(bloco));
    }

    private NoAST bloco() {
        exigir(TipoToken.ABRE_CHAVE, "'{'"); List<NoAST> comandos = new ArrayList<>();
        while (!eh(TipoToken.FECHA_CHAVE) && !eh(TipoToken.EOF)) comandos.add(comando());
        exigir(TipoToken.FECHA_CHAVE, "'}'"); return new NoAST("Bloco", comandos);
    }

    private NoAST comando() {
        if (tipoAtual() == TipoToken.ABRE_CHAVE) return bloco();
        if (ehPalavraTipo()) return declaracao();
        if (ehLexema("leia")) return leitura();
        if (ehLexema("escreva")) return escrita();
        if (ehLexema("se")) return condicional();
        if (ehLexema("enquanto")) return enquanto();
        if (ehLexema("para")) return para();
        if (eh(TipoToken.IDENTIFICADOR)) { NoAST a = atribuicao(); exigir(TipoToken.PONTO_VIRGULA, "';'"); return a; }
        throw erro("início de comando (tipo, identificador, leia, escreva, se, enquanto, para ou '{')");
    }

    private NoAST declaracao() {
        String tipo = avancar().getLexema(); List<NoAST> vars = new ArrayList<>();
        do { Token id = exigir(TipoToken.IDENTIFICADOR, "identificador"); List<NoAST> filhos = new ArrayList<>();
            if (aceitar(TipoToken.ATRIBUICAO)) filhos.add(expressao()); vars.add(new NoAST(id.getLexema(), filhos));
        } while (aceitar(TipoToken.VIRGULA));
        exigir(TipoToken.PONTO_VIRGULA, "';'"); return new NoAST("Declaração " + tipo, vars);
    }
    private NoAST atribuicao() { Token id = exigir(TipoToken.IDENTIFICADOR, "identificador"); exigir(TipoToken.ATRIBUICAO, "'='"); return new NoAST("Atribuição " + id.getLexema(), List.of(expressao())); }
    private NoAST leitura() { avancar(); exigir(TipoToken.ABRE_PARENTESE, "'('"); List<NoAST> xs = new ArrayList<>(); xs.add(new NoAST(exigir(TipoToken.IDENTIFICADOR, "identificador").getLexema())); while (aceitar(TipoToken.VIRGULA)) xs.add(new NoAST(exigir(TipoToken.IDENTIFICADOR, "identificador").getLexema())); exigir(TipoToken.FECHA_PARENTESE, "')'"); exigir(TipoToken.PONTO_VIRGULA, "';'"); return new NoAST("Leia", xs); }
    private NoAST escrita() { avancar(); exigir(TipoToken.ABRE_PARENTESE, "'('"); List<NoAST> xs = new ArrayList<>(); xs.add(expressao()); while (aceitar(TipoToken.VIRGULA)) xs.add(expressao()); exigir(TipoToken.FECHA_PARENTESE, "')'"); exigir(TipoToken.PONTO_VIRGULA, "';'"); return new NoAST("Escreva", xs); }
    private NoAST condicional() { avancar(); exigir(TipoToken.ABRE_PARENTESE, "'('"); NoAST c = expressao(); exigir(TipoToken.FECHA_PARENTESE, "')'"); List<NoAST> xs = new ArrayList<>(); xs.add(c); xs.add(comando()); if (ehLexema("senao")) { avancar(); xs.add(comando()); } return new NoAST("Se", xs); }
    private NoAST enquanto() { avancar(); exigir(TipoToken.ABRE_PARENTESE, "'('"); NoAST c = expressao(); exigir(TipoToken.FECHA_PARENTESE, "')'"); return new NoAST("Enquanto", List.of(c, comando())); }
    private NoAST para() { avancar(); exigir(TipoToken.ABRE_PARENTESE, "'('"); NoAST inicio;
        if (ehPalavraTipo()) { String tipo = avancar().getLexema(); Token id = exigir(TipoToken.IDENTIFICADOR, "identificador"); exigir(TipoToken.ATRIBUICAO, "'='"); inicio = new NoAST("Declaração " + tipo, List.of(new NoAST(id.getLexema(), List.of(expressao())))); }
        else inicio = atribuicao(); exigir(TipoToken.PONTO_VIRGULA, "';'"); NoAST teste = expressao(); exigir(TipoToken.PONTO_VIRGULA, "';'"); NoAST passo = atribuicao(); exigir(TipoToken.FECHA_PARENTESE, "')'"); return new NoAST("Para", List.of(inicio, teste, passo, comando())); }

    private NoAST expressao() { return binaria(this::expE, TipoToken.OU); }
    private NoAST expE() { return binaria(this::igualdade, TipoToken.E); }
    private NoAST igualdade() { NoAST n = relacional(); if (eh(TipoToken.IGUAL) || eh(TipoToken.DIFERENTE)) { Token op = avancar(); n = new NoAST(op.getLexema(), List.of(n, relacional())); if (eh(TipoToken.IGUAL) || eh(TipoToken.DIFERENTE)) throw erro("no máximo um operador de igualdade"); } return n; }
    private NoAST relacional() { NoAST n = aditiva(); if (ehRelacional()) { Token op = avancar(); n = new NoAST(op.getLexema(), List.of(n, aditiva())); if (ehRelacional()) throw erro("no máximo um operador relacional"); } return n; }
    private NoAST aditiva() { NoAST n = multiplicativa(); while (eh(TipoToken.ADICAO) || eh(TipoToken.SUBTRACAO)) { Token op = avancar(); n = new NoAST(op.getLexema(), List.of(n, multiplicativa())); } return n; }
    private NoAST multiplicativa() { NoAST n = unaria(); while (eh(TipoToken.MULTIPLICACAO) || eh(TipoToken.DIVISAO)) { Token op = avancar(); n = new NoAST(op.getLexema(), List.of(n, unaria())); } return n; }
    private NoAST unaria() { if (eh(TipoToken.NAO) || eh(TipoToken.SUBTRACAO)) { Token op = avancar(); return new NoAST("unário " + op.getLexema(), List.of(unaria())); } if (aceitar(TipoToken.ABRE_PARENTESE)) { NoAST n = expressao(); exigir(TipoToken.FECHA_PARENTESE, "')'"); return n; } Token t = atual(); if (t.getTipo() == TipoToken.NUMERO || t.getTipo() == TipoToken.TEXTO || t.getTipo() == TipoToken.BOOLEANO || t.getTipo() == TipoToken.IDENTIFICADOR) { avancar(); return new NoAST(t.getLexema()); } throw erro("literal, identificador, '!', '-' ou '('"); }

    private NoAST binaria(ExpressaoParser proximo, TipoToken operador) { NoAST n = proximo.parse(); while (aceitar(operador)) n = new NoAST(tokens.get(posicao - 1).getLexema(), List.of(n, proximo.parse())); return n; }
    private boolean ehPalavraTipo() { return ehLexema("inteiro") || ehLexema("real") || ehLexema("texto") || ehLexema("booleano"); }
    private boolean ehRelacional() { return eh(TipoToken.MAIOR) || eh(TipoToken.MENOR) || eh(TipoToken.MAIOR_IGUAL) || eh(TipoToken.MENOR_IGUAL); }
    private boolean ehLexema(String s) { return atual().getLexema().equals(s); }
    private boolean eh(TipoToken t) { return tipoAtual() == t; }
    private TipoToken tipoAtual() { return atual().getTipo(); }
    private Token atual() { return tokens.get(Math.min(posicao, tokens.size() - 1)); }
    private Token avancar() { return tokens.get(posicao++); }
    private boolean aceitar(TipoToken t) { if (!eh(t)) return false; avancar(); return true; }
    private Token exigir(TipoToken t, String esperado) { if (!eh(t)) throw erro(esperado); return avancar(); }
    private void exigirLexema(String s) { if (!ehLexema(s)) throw erro("'" + s + "'"); avancar(); }
    private IllegalArgumentException erro(String esperado) { Token t = atual(); return new IllegalArgumentException("Erro sintático na linha " + t.getLinha() + ", coluna " + t.getColuna() + ": encontrado '" + t.getLexema() + "' (" + t.getTipo() + "), esperado " + esperado + "."); }
    @FunctionalInterface private interface ExpressaoParser { NoAST parse(); }

    public static class NoAST {
        private final String valor; private final List<NoAST> filhos;
        public NoAST(String valor) { this(valor, List.of()); }
        public NoAST(String valor, List<NoAST> filhos) { this.valor = valor; this.filhos = new ArrayList<>(filhos); }
        public String getValor() { return valor; }
        public List<NoAST> getFilhos() { return List.copyOf(filhos); }
        @Override public String toString() { return filhos.isEmpty() ? valor : valor + filhos; }
    }
}
