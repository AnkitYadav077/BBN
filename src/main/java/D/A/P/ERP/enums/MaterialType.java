package D.A.P.ERP.enums;

/**
 * Which master a material on a bill of material belongs to.
 * <p>
 * The approved copies of a BOM store this as text, because they are flat records meant to be
 * read without joins. This enum is what the rest of the code uses, and the two spellings are the
 * same words on purpose.
 */
public enum MaterialType {
    YARN,
    SUB_ITEM,
    ACCESSORIES
}
