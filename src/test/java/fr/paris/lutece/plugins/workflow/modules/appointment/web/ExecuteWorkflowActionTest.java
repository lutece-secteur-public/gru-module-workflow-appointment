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
package fr.paris.lutece.plugins.workflow.modules.appointment.web;

import java.util.concurrent.TimeUnit;

import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.service.admin.AdminAuthenticationService;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

import org.junit.jupiter.api.Test;

/**
 * Covers the key signing the workflow action links sent by mail: it must bind each value, not their sum.
 */
public class ExecuteWorkflowActionTest extends LuteceTestCase
{
    private static final long TIMESTAMP = 1_790_000_000_000L;
    private static final int ID_ADMIN = 1;
    private static final String PAGE_OF_THE_ACTION = "jsp/admin/plugins/appointment/ManageAppointments.jsp?view=viewWorkflowActionForm";

    /**
     * The same values give the same key, so a link sent by mail is accepted back.
     */
    @Test
    public void testSameValuesSameKey( )
    {
        assertEquals( ExecuteWorkflowAction.computeAuthenticationKey( 12, 5, TIMESTAMP, 9001 ),
                ExecuteWorkflowAction.computeAuthenticationKey( 12, 5, TIMESTAMP, 9001 ) );
    }

    /**
     * Another admin user with a timestamp shifted by the difference keeps the sum of the values: the key must still
     * change, or a received link would be turned into one of another administrator.
     */
    @Test
    public void testValuesWithTheSameSumGiveAnotherKey( )
    {
        String strReceived = ExecuteWorkflowAction.computeAuthenticationKey( 12, 5, TIMESTAMP, 9001 );
        String strForged = ExecuteWorkflowAction.computeAuthenticationKey( 12, 1, TIMESTAMP + 4, 9001 );

        assertFalse( strReceived.equals( strForged ) );
    }

    /**
     * Moving a value from one field to another keeps the concatenation of the digits: the separator must keep them apart.
     */
    @Test
    public void testShiftedDigitsGiveAnotherKey( )
    {
        assertFalse( ExecuteWorkflowAction.computeAuthenticationKey( 12, 5, TIMESTAMP, 9001 )
                .equals( ExecuteWorkflowAction.computeAuthenticationKey( 1, 25, TIMESTAMP, 9001 ) ) );
    }

    /**
     * A valid link opens the page of the action in the back office, and leaves the session as it is
     */
    @Test
    public void testValidLinkOpensThePageOfTheAction( )
    {
        MockHttpServletRequest request = link( 2, ID_ADMIN );

        String strUrl = new ExecuteWorkflowAction( ).doExecuteWorkflowAction( request, null );

        assertTrue( strUrl.contains( PAGE_OF_THE_ACTION ) && strUrl.contains( "id_action=12" ) && strUrl.contains( "id_appointment=9001" ), strUrl );
        assertNull( AdminAuthenticationService.getInstance( ).getRegisteredUser( request ) );
    }

    /**
     * The administrator who is signed in stays the same, whoever the link was sent to
     */
    @Test
    public void testValidLinkKeepsTheSignedInAdministrator( ) throws Exception
    {
        MockHttpServletRequest request = link( 0, ID_ADMIN );
        AdminUser other = createAdministrator( );
        try
        {
            AdminAuthenticationService.getInstance( ).registerUser( request, other );

            assertTrue( new ExecuteWorkflowAction( ).doExecuteWorkflowAction( request, null ).contains( PAGE_OF_THE_ACTION ) );
            assertEquals( other.getUserId( ), AdminAuthenticationService.getInstance( ).getRegisteredUser( request ).getUserId( ) );
        }
        finally
        {
            AdminUserHome.remove( other.getUserId( ) );
        }
    }

    /**
     * A link is valid 3 days by default
     */
    @Test
    public void testExpiredLinkIsRefused( )
    {
        assertRefused( link( 4, ID_ADMIN ) );
    }

    /**
     * Another key, an administrator who does not exist, a missing value or too many digits: refused, without an error
     */
    @Test
    public void testInvalidLinkIsRefused( )
    {
        MockHttpServletRequest otherKey = link( 0, ID_ADMIN );
        otherKey.setParameter( "key", "0" );
        MockHttpServletRequest missing = link( 0, ID_ADMIN );
        missing.setParameter( "key", "" );
        MockHttpServletRequest tooLong = link( 0, ID_ADMIN );
        tooLong.setParameter( "id_action", "99999999999999" );

        assertRefused( otherKey );
        assertRefused( missing );
        assertRefused( tooLong );
        assertRefused( link( 0, 987654 ) );
        assertRefused( link( 0, 0 ) );
    }

    private static AdminUser createAdministrator( )
    {
        String strName = "junit_" + System.nanoTime( );
        AdminUser user = new AdminUser( );
        user.setAccessCode( strName );
        user.setFirstName( strName );
        user.setLastName( strName );
        user.setEmail( strName + "@lutece.fr" );
        user.setStatus( AdminUser.ACTIVE_CODE );
        AdminUserHome.create( user );
        return AdminUserHome.findUserByLogin( strName );
    }

    private static void assertRefused( MockHttpServletRequest request )
    {
        String strUrl = new ExecuteWorkflowAction( ).doExecuteWorkflowAction( request, null );
        assertFalse( strUrl.contains( PAGE_OF_THE_ACTION ), strUrl );
        assertNull( AdminAuthenticationService.getInstance( ).getRegisteredUser( request ) );
    }

    private static MockHttpServletRequest link( int nAgeInDays, int nIdAdminUser )
    {
        long lTimestamp = System.currentTimeMillis( ) - TimeUnit.DAYS.toMillis( nAgeInDays );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.addHeader( "Host", "front.example.test" );
        request.addParameter( "id_action", "12" );
        request.addParameter( "id_admin_user", String.valueOf( nIdAdminUser ) );
        request.addParameter( "id_resource", "9001" );
        request.addParameter( "timestamp", String.valueOf( lTimestamp ) );
        request.addParameter( "key", ExecuteWorkflowAction.computeAuthenticationKey( 12, nIdAdminUser, lTimestamp, 9001 ) );

        return request;
    }
}
