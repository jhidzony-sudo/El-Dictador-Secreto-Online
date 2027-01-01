package game.datastructures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Catalog of readable Spanish democratic (Blue/Liberal) and authoritarian (Red/Fascist)
 * laws used in both CLASSIC and EPIC game modes.
 */
public final class PolicyCatalog {

    private static final List<Policy> LIBERAL_LAWS = Collections.unmodifiableList(buildLiberalLaws());
    private static final List<Policy> FASCIST_LAWS = Collections.unmodifiableList(buildFascistLaws());

    private PolicyCatalog() {
    }

    private static List<Policy> buildLiberalLaws() {
        List<Policy> list = new ArrayList<>(10);
        list.add(new Policy(Policy.Type.LIBERAL, "L01",
                "Educación Pública Gratuita",
                "Garantiza escuelas públicas, libros y becas para que ningún joven quede fuera del aula por falta de recursos."));
        list.add(new Policy(Policy.Type.LIBERAL, "L02",
                "Salud Universal",
                "Financia hospitales públicos, vacunación gratuita y atención médica digna para todas las familias."));
        list.add(new Policy(Policy.Type.LIBERAL, "L03",
                "Prensa Libre y Transparencia",
                "Protege el periodismo independiente y obliga al Estado a publicar cada contrato y gasto público."));
        list.add(new Policy(Policy.Type.LIBERAL, "L04",
                "Jornada de 8 Horas y Salario Digno",
                "Establece descansos pagados, salario mínimo vital y protección efectiva frente a abusos laborales."));
        list.add(new Policy(Policy.Type.LIBERAL, "L05",
                "Agua Potable y Áreas Verdes",
                "Asegura acceso comunitario al agua limpia y preserva parques y espacios públicos en cada barrio."));
        list.add(new Policy(Policy.Type.LIBERAL, "L06",
                "Justicia Independiente",
                "Blinda a los tribunales frente a presiones políticas y garantiza juicios públicos con defensa legal."));
        list.add(new Policy(Policy.Type.LIBERAL, "L07",
                "Ciencia, Becas y Cultura",
                "Impulsa universidades, bibliotecas abiertas, laboratorios públicos y centros culturales en todo el país."));
        list.add(new Policy(Policy.Type.LIBERAL, "L08",
                "Protección Ambiental y Bosques",
                "Declara reservas naturales protegidas y sanciona la contaminación de ríos, selvas y bosques."));
        list.add(new Policy(Policy.Type.LIBERAL, "L09",
                "Vivienda Digna Comunitaria",
                "Promueve créditos justos y urbanismo vecinal para que las familias trabajadoras accedan a un hogar seguro."));
        list.add(new Policy(Policy.Type.LIBERAL, "L10",
                "Transporte Público Accesible",
                "Amplía rutas seguras y tarifas solidarias para conectar comunidades obreras, escuelas y hospitales."));
        return list;
    }

    private static List<Policy> buildFascistLaws() {
        List<Policy> list = new ArrayList<>(16);
        list.add(new Policy(Policy.Type.FASCIST, "F01",
                "Recorte a Hospitales Infantiles",
                "Desvía el presupuesto de pediatría y medicamentos esenciales hacia cuarteles y seguridad interna."));
        list.add(new Policy(Policy.Type.FASCIST, "F02",
                "Ley de Delación Vecinal",
                "Premia con raciones y privilegios a quien denuncie en secreto a vecinos, colegas o familiares críticos."));
        list.add(new Policy(Policy.Type.FASCIST, "F03",
                "Censura Total de Prensa",
                "Clausura periódicos y emisoras independientes; toda noticia requiere sello oficial antes de publicarse."));
        list.add(new Policy(Policy.Type.FASCIST, "F04",
                "Suspensión del Derecho a Defensa",
                "Permite detenciones indefinidas sin orden judicial ni abogado bajo la sola sospecha de deslealtad."));
        list.add(new Policy(Policy.Type.FASCIST, "F05",
                "Quema de Libros y Archivo Único",
                "Retira obras prohibidas de bibliotecas y reescribe la historia oficial bajo un único relato estatal."));
        list.add(new Policy(Policy.Type.FASCIST, "F06",
                "Racionamiento por Lealtad",
                "Condiciona el acceso a alimentos y combustible a la afiliación comprobada al partido gobernante."));
        list.add(new Policy(Policy.Type.FASCIST, "F07",
                "Toque de Queda Permanente",
                "Prohíbe reuniones nocturnas y autoriza patrullas armadas a registrar viviendas sin previo aviso."));
        list.add(new Policy(Policy.Type.FASCIST, "F08",
                "Abolición de Sindicatos y Huelgas",
                "Disuelve gremios obreros, congela salarios y castiga con prisión cualquier protesta laboral."));
        list.add(new Policy(Policy.Type.FASCIST, "F09",
                "Vigilancia de Correspondencia",
                "Ordena la apertura sistemática de cartas, telégrafos y comunicaciones privadas de la ciudadanía."));
        list.add(new Policy(Policy.Type.FASCIST, "F10",
                "Impuesto de Guerra a las Familias",
                "Exige contribuciones forzosas sobre alimentos básicos y pequeños ahorros para financiar el aparato militar."));
        list.add(new Policy(Policy.Type.FASCIST, "F11",
                "Disolución de Municipios Electos",
                "Destituye alcaldes elegidos por voto popular y los reemplaza con interventores designados por decreto."));
        list.add(new Policy(Policy.Type.FASCIST, "F12",
                "Trabajo Forzado para Opositores",
                "Envía a disidentes y críticos del régimen a campos de obras estatales sin juicio ni remuneración."));
        list.add(new Policy(Policy.Type.FASCIST, "F13",
                "Cierre de Fronteras y Salvoconductos",
                "Impide viajar dentro o fuera del país sin permiso policial firmado por autoridades del régimen."));
        list.add(new Policy(Policy.Type.FASCIST, "F14",
                "Adoctrinamiento Escolar Obligatorio",
                "Sustituye programas cívicos por juramentos al líder y vigila a docentes que cuestionen el temario."));
        list.add(new Policy(Policy.Type.FASCIST, "F15",
                "Confiscación de Tierras Comunitarias",
                "Expropia tierras ejidales y cooperativas locales sin indemnización para entregarlas a mandos leales."));
        list.add(new Policy(Policy.Type.FASCIST, "F16",
                "Tribunales Secretos sin Apelación",
                "Crea cortes cerradas que dictan condenas sumarias basadas en informes anónimos e inapelables."));
        return list;
    }

    public static List<Policy> getAllLiberalPolicies() {
        return LIBERAL_LAWS;
    }

    public static List<Policy> getAllFascistPolicies() {
        return FASCIST_LAWS;
    }

    /**
     * Selects {@code liberalCount} distinct democratic laws and {@code fascistCount}
     * distinct authoritarian laws, shuffled with {@code random}.
     */
    public static List<Policy> createDeckPolicies(int liberalCount, int fascistCount, Random random) {
        Random rng = random != null ? random : new Random();
        List<Policy> result = new ArrayList<>(liberalCount + fascistCount);

        List<Policy> libPool = new ArrayList<>(LIBERAL_LAWS);
        Collections.shuffle(libPool, rng);
        for (int i = 0; i < liberalCount; i++) {
            result.add(libPool.get(i % libPool.size()));
        }

        List<Policy> fasPool = new ArrayList<>(FASCIST_LAWS);
        Collections.shuffle(fasPool, rng);
        for (int i = 0; i < fascistCount; i++) {
            result.add(fasPool.get(i % fasPool.size()));
        }

        return result;
    }
}
