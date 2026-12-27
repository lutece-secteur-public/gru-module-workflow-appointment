/*
 * Copyright (c) 2002-2022, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.appointment.service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Locale;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.collections.CollectionUtils;

import fr.paris.lutece.plugins.appointment.business.user.User;
import fr.paris.lutece.plugins.appointment.service.AppointmentService;
import fr.paris.lutece.plugins.appointment.service.AppointmentUtilities;
import fr.paris.lutece.plugins.appointment.service.FormService;
import fr.paris.lutece.plugins.appointment.web.dto.AppointmentDTO;
import fr.paris.lutece.plugins.appointment.web.dto.AppointmentFormDTO;
import fr.paris.lutece.plugins.genericattributes.business.GenericAttributeError;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.plugins.workflowcore.service.resource.IResourceHistoryService;
import fr.paris.lutece.plugins.workflowcore.service.task.SimpleTask;
import fr.paris.lutece.portal.service.admin.AdminUserService;
import fr.paris.lutece.portal.service.i18n.I18nService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * TaskUpddateAppointment
 */
@Dependent
@Named( "workflow-appointment.taskUpdateAppointment" )
public class TaskUpdateAppointment extends SimpleTask
{
    private static final Logger LOGGER = LogManager.getLogger( );

    private static final String PARAMETER_EMAIL = "email";
    private static final String PARAMETER_EMAIL_CONFIRMATION = "emailConfirm";
    private static final String PARAMETER_ID_FORM = "id_form";
    private static final String PARAMETER_LAST_NAME = "lastname";
    private static final String PARAMETER_FIRST_NAME = "firstname";

    // MESSAGES
    private static final String MESSAGE_UPDATE_APPOINTMENT = "module.workflow.appointment.task_update_appointment.title";

    // SERVICES
    @Inject
    private IResourceHistoryService _resourceHistoryService;

    /**
     * {@inheritDoc}
     */
    @Override
    public void processTask( int nIdResourceHistory, HttpServletRequest request, Locale locale )
    {
        ResourceHistory resourceHistory = _resourceHistoryService.findByPrimaryKey( nIdResourceHistory );
        AppointmentDTO appointmentDTO = AppointmentService.buildAppointmentDTOFromIdAppointment( resourceHistory.getIdResource( ) );

        String strEmail = request.getParameter( PARAMETER_EMAIL );
        String strEmailConfirm = request.getParameter( PARAMETER_EMAIL_CONFIRMATION );
        String strIdForm = request.getParameter( PARAMETER_ID_FORM );
        AppointmentFormDTO form = FormService.buildAppointmentForm( Integer.parseInt( strIdForm ), 0 );

        List<GenericAttributeError> listFormErrors = new ArrayList<>( );
        AppointmentUtilities.checkEmail( strEmail, strEmailConfirm, form, locale, listFormErrors );
        AppointmentUtilities.fillAppointmentDTO( appointmentDTO, appointmentDTO.getNbBookedSeats( ), strEmail, strEmailConfirm ,
                request.getParameter( PARAMETER_FIRST_NAME ), request.getParameter( PARAMETER_LAST_NAME ));

        AppointmentUtilities.validateFormAndEntries( appointmentDTO, request, listFormErrors, AdminUserService.getAdminUser( request ) != null );
        AppointmentUtilities.fillInListResponseWithMapResponse( appointmentDTO );
        AppointmentUtilities.setAppointmentPhoneNumberValuesFromResponse( appointmentDTO );

        if ( CollectionUtils.isEmpty( listFormErrors ) )
        {
            User user = appointmentDTO.getUser( );
            user.setEmail( appointmentDTO.getEmail( ) );
            user.setFirstName( appointmentDTO.getFirstName( ) );
            user.setLastName( appointmentDTO.getLastName( ) );
            user.setPhoneNumber( appointmentDTO.getPhoneNumber( ) );
            AppointmentService.updateAppointmentDTO( appointmentDTO.getIdAppointment( ), user, appointmentDTO.getListResponse( ),
                    AdminUserService.getAdminUser( request ) != null );
        }
        else
        {
            LOGGER.error( "Appointment {} not updated: {}", appointmentDTO.getIdAppointment( ),
                    listFormErrors.stream( ).map( GenericAttributeError::getErrorMessage ).collect( Collectors.joining( " | " ) ) );
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getTitle( Locale locale )
    {
        return I18nService.getLocalizedString( MESSAGE_UPDATE_APPOINTMENT, locale );
    }
}
