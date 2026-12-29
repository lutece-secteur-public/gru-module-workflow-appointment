# gru-module-workflow-appointment
Module that links appointments to workflows

## Tasks that do nothing

These cases do not stop the action:

* The change of status of an appointment, when the new status is not configured: the appointment is not changed, a WARN gives the id of the task.
* The notification of an appointment without address: nobody is notified, a DEBUG line gives the id of the appointment.

## Links to cancel or validate an appointment

The links `url_cancel` and `url_validate` sent to an administrator lead to a page of the front office, even when the action is done in the back office. They use `lutece.prod.url`: set it on a site whose back office and front office have different URLs. Without it, they use the URL of the request.
