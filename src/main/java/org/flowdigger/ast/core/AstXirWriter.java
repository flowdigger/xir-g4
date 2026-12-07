package org.flowdigger.ast.core;

import org.flowdigger.ast.core.model.AstClass;
import org.flowdigger.ast.core.model.AstInheritance;
import org.flowdigger.ast.core.model.AstModel;
import org.flowdigger.ast.core.model.AstRelation;
import org.flowdigger.ast.core.model.RelationKind;

import java.util.Comparator;
import java.util.Objects;

/**
 * Renders AST classes and relationships as an XIR 1 XDM sequence.
 */
public final class AstXirWriter {
    public String write(final AstModel astModel) {
        Objects.requireNonNull(astModel, "astModel");
        final StringBuilder out = new StringBuilder("(?xdm)");

        astModel.classes().stream()
                .map(AstClass::name)
                .sorted()
                .forEach(name -> emit(out, "class", name));

        astModel.relations().stream()
                .sorted(Comparator
                        .comparing(AstRelation::sourceClass)
                        .thenComparing(AstRelation::roleName)
                        .thenComparing(AstRelation::targetClass)
                        .thenComparing(rel -> rel.kind() == RelationKind.REF ? "ref" : "rel")
                        .thenComparing(rel -> rel.cardinality().symbol()))
                .forEach(rel -> emit(
                        out,
                        rel.kind() == RelationKind.REF ? "ref" : "rel",
                        rel.sourceClass(),
                        rel.roleName(),
                        rel.targetClass(),
                        rel.cardinality().symbol()
                ));

        astModel.inheritances().stream()
                .sorted(Comparator
                        .comparing(AstInheritance::childClass)
                        .thenComparing(AstInheritance::parentClass))
                .forEach(isa -> emit(out, "isa", isa.childClass(), isa.parentClass()));

        return out.append('\n').toString();
    }

    private static void emit(final StringBuilder out, final String nodeName, final String... values) {
        out.append('\n').append('(').append(nodeName);
        for (String value : values) {
            out.append(' ').append(scalar(value));
        }
        out.append(')');
    }

    private static String scalar(final String value) {
        Objects.requireNonNull(value, "AST value");
        boolean quote = value.isEmpty() || looksLikeAssociation(value);
        for (int i = 0; i < value.length() && !quote; i++) {
            char ch = value.charAt(i);
            quote = Character.isWhitespace(ch) || Character.isSpaceChar(ch)
                    || "(){}[]\"\\".indexOf(ch) >= 0;
        }
        if (!quote) {
            return value;
        }
        return '"' + value.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    private static boolean looksLikeAssociation(final String value) {
        int equals = value.indexOf('=');
        if (equals <= 0) return false;
        boolean atStart = true;
        boolean colon = false;
        for (int i = 0; i < equals;) {
            int ch = value.codePointAt(i);
            i += Character.charCount(ch);
            if (ch == ':') {
                if (atStart || colon) return false;
                atStart = true;
                colon = true;
            } else if (atStart) {
                // XIR 1 Unicode name rules are not final; quote non-ASCII candidates conservatively.
                if (ch < 0x80 && !Character.isLetter(ch) && ch != '_') return false;
                atStart = false;
            } else if (ch < 0x80 && !Character.isLetterOrDigit(ch) && ch != '_' && ch != '-' && ch != '.') {
                return false;
            }
        }
        return !atStart;
    }
}
