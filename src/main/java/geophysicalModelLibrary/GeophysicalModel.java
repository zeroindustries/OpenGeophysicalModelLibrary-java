package geophysicalModelLibrary;



/**
 * Represents an environmental geophysical model: gravity field, magnetic field, atmosphere, terrain or geoid.
 * <p>
 * Every model has a name that identifies it, so that models that must agree can be checked against each other.
 * For example, a terrain model measured above mean sea level must be paired with the geoid that defines its mean sea level.
 */
public interface GeophysicalModel
{
	/**
	 * Returns the name that identifies the model: a short identifier without spaces, such as "EGM2008" or "ISA_troposphere".
	 * <p>
	 * A model loaded from a file takes its name from the file, when the file declares one.
	 *
	 * @return	name of the model.
	 */
	String getModelName();
}
