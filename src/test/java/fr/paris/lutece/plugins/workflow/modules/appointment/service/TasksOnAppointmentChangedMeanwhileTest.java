/*
 * Copyright (c) 2002-2026, City of Paris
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

import java.util.Locale;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.appointment.business.appointment.Appointment;
import fr.paris.lutece.plugins.appointment.web.dto.AppointmentDTO;
import fr.paris.lutece.plugins.workflow.modules.appointment.business.EmailDTO;
import fr.paris.lutece.plugins.workflow.modules.appointment.business.TaskNotifyAppointmentConfig;
import fr.paris.lutece.plugins.workflow.modules.appointment.business.TaskUpdateAppointmentCancelActionConfig;
import fr.paris.lutece.plugins.workflow.modules.appointment.web.UpdateAdminAppointmentTaskComponent;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.http.HttpServletRequest;

/**
 * The tasks only write the columns that they change
 */
public class TasksOnAppointmentChangedMeanwhileTest extends AbstractAppointmentChangedMeanwhileTest
{
    private static final int ID_HISTORY = 1;
    private static final int ID_CANCEL = 21;
    private static final int ID_REPORT = 22;
    private static final int ID_ADMIN = 1;

    @Test
    public void testActionsOfACancelledAppointment( )
    {
        runWhileCancelled( this::updateActions );
    }

    @Test
    public void testActionsOfARemindedAppointment( )
    {
        runWhileReminded( this::updateActions );
        assertActions( ID_CANCEL, ID_REPORT );
    }

    @Test
    public void testNotificationOfACancelledAppointment( )
    {
        runWhileCancelled( this::notifyUser );
    }

    @Test
    public void testNotificationOfARemindedAppointment( )
    {
        runWhileReminded( this::notifyUser );
        assertActions( ID_CANCEL, 12 );
    }

    @Test
    public void testAdministratorOfACancelledAppointment( )
    {
        runWhileCancelled( this::chooseAdministrator );
    }

    @Test
    public void testAdministratorOfARemindedAppointment( )
    {
        runWhileReminded( this::chooseAdministrator );
        assertEquals( ID_ADMIN, stored( ).getIdAdminUser( ) );
        assertActions( 11, 12 );
    }

    /** Nothing changes meanwhile: the columns of each task are written */
    @Test
    public void testColumnsOfTheTasks( )
    {
        notifyUser( );
        assertActions( ID_CANCEL, 12 );
        updateActions( );
        assertActions( ID_CANCEL, ID_REPORT );
        chooseAdministrator( );
        assertEquals( ID_ADMIN, stored( ).getIdAdminUser( ) );
    }

    private void updateActions( )
    {
        TaskUpdateAppointmentCancelActionConfig config = new TaskUpdateAppointmentCancelActionConfig( );
        config.setIdActionCancel( ID_CANCEL );
        config.setIdActionReport( ID_REPORT );
        TaskUpdateAppointmentCancelReportAction task = new TaskUpdateAppointmentCancelReportAction( );
        setService( TaskUpdateAppointmentCancelReportAction.class, task, "_resourceHistoryService", history( ID_HISTORY ) );
        setService( TaskUpdateAppointmentCancelReportAction.class, task, "_taskUpdateAppointmentCancelActionConfigService", config );
        task.processTask( ID_HISTORY, new MockHttpServletRequest( ), Locale.FRENCH );
    }

    private void notifyUser( )
    {
        TaskNotifyAppointmentConfig config = new TaskNotifyAppointmentConfig( );
        config.setIdActionCancel( ID_CANCEL );
        TaskNotifyAppointment task = new TaskNotifyAppointment( )
        {
            @Override
            public EmailDTO sendEmail( AppointmentDTO appointment, ResourceHistory resourceHistory, HttpServletRequest request, Locale locale,
                    TaskNotifyAppointmentConfig notifyAppointmentDTO, String strEmail )
            {
                return new EmailDTO( "subject", "content" );
            }
        };
        setService( TaskNotifyAppointment.class, task, "_resourceHistoryService", history( ID_HISTORY ) );
        setService( TaskNotifyAppointment.class, task, "_taskNotifyAppointmentConfigService", config );
        task.processTask( ID_HISTORY, new MockHttpServletRequest( ), Locale.FRENCH );
    }

    private void chooseAdministrator( )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addParameter( "id_admin_user", String.valueOf( ID_ADMIN ) );
        assertNull( CDI.current( ).select( UpdateAdminAppointmentTaskComponent.class ).get( ).doValidateTask( _nIdAppointment,
                Appointment.APPOINTMENT_RESOURCE_TYPE, request, Locale.FRENCH, null ) );
    }

    private void assertActions( int nIdActionCancelled, int nIdActionReported )
    {
        assertEquals( nIdActionCancelled, stored( ).getIdActionCancelled( ) );
        assertEquals( nIdActionReported, stored( ).getIdActionReported( ) );
    }
}
