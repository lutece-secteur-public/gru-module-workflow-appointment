# gru-module-workflow-appointment
Module that links appointments to workflows

## Tasks that do nothing

These cases do not stop the action:

* The change of status of an appointment, when the new status is not configured: the appointment is not changed, a WARN gives the id of the task.
* The notification of an appointment without address: nobody is notified, a DEBUG line gives the id of the appointment.
