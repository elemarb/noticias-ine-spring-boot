@echo off
REM ============================================================
REM  Abre en el firewall de Windows los puertos de la LAN:
REM    8080   -> API + panel Spring Boot
REM    5672   -> RabbitMQ AMQP (si un colega corre otra app cliente)
REM    15672  -> Consola web de RabbitMQ (http://192.168.31.2:15672)
REM  Al ejecutarlo aparece el aviso de UAC: aceptar "Si".
REM  (Se necesita una sola vez en esta PC.)
REM ============================================================
echo.
echo Se pedira permiso de administrador en la ventana UAC...
powershell -NoProfile -Command "Start-Process cmd -Verb RunAs -ArgumentList '/c netsh advfirewall firewall add rule name=\"Spring Boot 8080 LAN\" dir=in action=allow protocol=tcp localport=8080 profile=any & netsh advfirewall firewall add rule name=\"RabbitMQ 5672 LAN\" dir=in action=allow protocol=tcp localport=5672 profile=any & netsh advfirewall firewall add rule name=\"RabbitMQ 15672 LAN\" dir=in action=allow protocol=tcp localport=15672 profile=any & echo LISTO: puertos 8080, 5672 y 15672 abiertos. Presione una tecla & pause >nul'"
if errorlevel 1 (
  echo No se pudo lanzar la ventana elevada.
)
echo Verifique en la ventana azul que diga "LISTO: puertos 8080, 5672 y 15672 abiertos".
pause
