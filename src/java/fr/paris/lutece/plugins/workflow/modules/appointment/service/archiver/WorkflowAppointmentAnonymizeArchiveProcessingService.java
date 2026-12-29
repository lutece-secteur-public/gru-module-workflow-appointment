package fr.paris.lutece.plugins.workflow.modules.appointment.service.archiver;

import org.apache.logging.log4j.LogManager;
import fr.paris.lutece.util.http.SecurityUtil;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.appointment.business.appointment.Appointment;
import fr.paris.lutece.plugins.appointment.business.appointment.AppointmentResponseHome;
import fr.paris.lutece.plugins.appointment.business.form.Form;
import fr.paris.lutece.plugins.appointment.business.slot.Slot;
import fr.paris.lutece.plugins.appointment.business.user.User;
import fr.paris.lutece.plugins.appointment.business.user.UserHome;
import fr.paris.lutece.plugins.appointment.service.AppointmentService;
import fr.paris.lutece.plugins.appointment.service.FormService;
import fr.paris.lutece.plugins.appointment.service.SlotService;
import fr.paris.lutece.plugins.appointment.service.UserService;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.EntryHome;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.business.ResponseHome;
import fr.paris.lutece.plugins.genericattributes.service.anonymization.IEntryAnonymizationType;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.workflow.modules.appointment.service.archiver.anonymization.IAnonymizationService;
import fr.paris.lutece.plugins.workflow.modules.archive.service.AbstractArchiveProcessingService;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceWorkflow;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.inject.Named;

@ApplicationScoped
@Named( "workflow-appointment.workflowAppointmentAnonymizeArchiveProcessingService" )
public class WorkflowAppointmentAnonymizeArchiveProcessingService extends AbstractArchiveProcessingService
{
	
	public static final String BEAN_NAME = "workflow-appointment.workflowAppointmentAnonymizeArchiveProcessingService";

	private static final RepeatedErrorLog NOT_ANONYMIZED = new RepeatedErrorLog( LogManager.getLogger( ) );

	@Inject
	private Instance<IAnonymizationService> _anonymizationServices;

	/**
	 * The form of the appointment asks for an anonymization, but no service handles its pattern: the appointment must not be archived, or the name, the
	 * e-mail and the phone number of the user would stay for good
	 */
	@Override
	public boolean canArchive( ResourceWorkflow resourceWorkflow )
	{
		Appointment appointment = AppointmentService.findAppointmentById( resourceWorkflow.getIdResource( ) );
		Form form = appointment != null ? findForm( appointment ) : null;
		if ( form == null || !form.isAnonymizable( ) || UserService.findUserById( appointment.getIdUser( ) ) == null )
		{
			return true;
		}
		String strKey = "pattern." + form.getIdForm( );
		if ( getAnonymizationServiceByPattern( form.getAnonymizationPattern( ) ) == null )
		{
			NOT_ANONYMIZED.errorWithoutException( strKey, "The appointments of the form " + form.getIdForm( )
					+ " are not anonymized nor archived: no service handles the anonymization pattern of the form, choose another one" );
			return false;
		}
		NOT_ANONYMIZED.end( strKey );
		return true;
	}

	@Override
	public void archiveResource(ResourceWorkflow resourceWorkflow)
	{
		Appointment appointment = AppointmentService.findAppointmentById( resourceWorkflow.getIdResource() );
		if (appointment != null)
		{
			anonymizeUserInfos(appointment);
			anonymizeGenericAttributesEntries(appointment);
		}
	}
	
	private static Form findForm( Appointment appointment )
	{
		List<Slot> slotList = SlotService.findListSlotByIdAppointment( appointment.getIdAppointment( ) );
		return ( slotList != null && !slotList.isEmpty( ) ) ? FormService.findFormLightByPrimaryKey( slotList.get( 0 ).getIdForm( ) ) : null;
	}

	private void anonymizeUserInfos(Appointment appointment)
	{
		Form form = findForm( appointment );
		if ( form == null )
		{
			NOT_ANONYMIZED.warnWithoutException( "slot", "The user of the appointment " + appointment.getIdAppointment( )
					+ " is not anonymized: the appointment has no slot or no form" );
		}
		else if ( !form.isAnonymizable( ) )
		{
			NOT_ANONYMIZED.warnWithoutException( "form." + form.getIdForm( ), "The user of the appointment " + appointment.getIdAppointment( )
					+ " keeps its name, e-mail and phone number: the archive task asks for an anonymization, but it is not active in the form " + form.getIdForm( )
					+ " (" + SecurityUtil.logForgingProtect( form.getTitle( ) ) + "). Activate it in the parameters of the form, or change the archive task" );
		}
		User user = UserService.findUserById( appointment.getIdUser( ) );
		if (user != null && form != null && form.isAnonymizable())
		{
			 IAnonymizationService anonymizationService = getAnonymizationServiceByPattern(form.getAnonymizationPattern());
			 if (anonymizationService != null)
			 {
				 anonymizeUser( user, form, anonymizationService );
				 UserHome.update(user);
			 }
		}
	}

	/**
	 * Replaces the personal data of the user of an appointment: names and e-mail by the anonymised value, phone number and
	 * GUID (account of the user) removed.
	 *
	 * @param user
	 *            the user
	 * @param form
	 *            the form of the appointment
	 * @param anonymizationService
	 *            the anonymisation service of the pattern of the form
	 */
	static void anonymizeUser( User user, Form form, IAnonymizationService anonymizationService )
	{
		user.setFirstName( anonymizationService.getAnonymisedValue( form ) );
		user.setLastName( anonymizationService.getAnonymisedValue( form ) );
		user.setEmail( anonymizationService.getAnonymisedValue( form ) );
		user.setPhoneNumber( null );
		user.setGuid( null );
	}
	
	private IAnonymizationService getAnonymizationServiceByPattern(String pattern)
	{
		for ( IAnonymizationService anonymizationService : _anonymizationServices )
		{
			if ( StringUtils.equals( pattern, anonymizationService.getPattern( ) ) )
			{
				return anonymizationService;
			}
		}
		return null;
	}
	
	private void anonymizeGenericAttributesEntries(Appointment appointment)
	{
		List<Response> listResponses = AppointmentResponseHome.findListResponse(appointment.getIdAppointment());
		for (Response response : listResponses)
		{
			Entry entry = EntryHome.findByPrimaryKey(response.getEntry().getIdEntry());
			IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( entry );
			boolean first = true;
			for ( IEntryAnonymizationType wildcard : entryTypeService.getValidWildcards( ) )
		    {
		        wildcard.getAnonymisationTypeService( ).anonymizeResponse( entry, response, first );
		        first = false;
		    }
		    ResponseHome.update( response );
		}
	}
}
