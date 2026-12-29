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

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.plugins.appointment.web.dto.AppointmentDTO;
import fr.paris.lutece.plugins.workflow.modules.appointment.business.TaskNotifyAdminAppointmentConfig;
import fr.paris.lutece.plugins.workflow.modules.appointment.provider.AppointmentWorkflowConstants;

/**
 * The links of the notification of an administrator that cancel or validate an appointment: their page is in the front office
 */
public class TaskNotifyAdminAppointmentUrlTest extends LuteceTestCase
{
    private static final String FRONT_URL = "https://front.example.test/site";

    private static MockHttpServletRequest request( String strHost, String strServletPath )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", strHost );
        request.setServletPath( strServletPath );

        return request;
    }

    @AfterEach
    public void clearUrls( )
    {
        System.clearProperty( "lutece.prod.url" );
        System.clearProperty( "lutece.admin.prod.url" );
    }

    /**
     * An action done in the back office, which has another host: the links lead to the front office
     */
    @Test
    public void testLinksLeadToTheFrontOffice( )
    {
        System.setProperty( "lutece.prod.url", FRONT_URL );

        assertLinks( FRONT_URL + "/jsp/site/" );
    }

    /**
     * Without property, the links keep the url of the request
     */
    @Test
    public void testLinksWithoutProperty( )
    {
        assertLinks( "http://admin.example.test" );
    }

    private static void assertLinks( String strStart )
    {
        Map<String, Object> model = new HashMap<>( );
        TaskNotifyAdminAppointment.addAdminValuesToModel( request( "admin.example.test", "/jsp/admin/plugins/appointment/ViewAppointment.jsp" ), model,
                new TaskNotifyAdminAppointmentConfig( ), new AppointmentDTO( ) );

        for ( String strMarker : new String [ ] { AppointmentWorkflowConstants.MARK_URL_CANCEL, AppointmentWorkflowConstants.MARK_URL_VALIDATE } )
        {
            String strUrl = (String) model.get( strMarker );
            assertTrue( strUrl.startsWith( strStart ) && strUrl.contains( "/jsp/site/" ), strUrl );
        }
    }
}
