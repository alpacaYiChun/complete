Under windows:

Go to the folder with pom.xml.

build:
mvn clean package

start cluster:
start "" /B java -jar target\spring-boot-complete-0.0.1-SNAPSHOT.jar --spring.profiles.active=node --server.port=8081
start "" /B java -jar target\spring-boot-complete-0.0.1-SNAPSHOT.jar --spring.profiles.active=node --server.port=8082
start "" /B java -jar target\spring-boot-complete-0.0.1-SNAPSHOT.jar --spring.profiles.active=node --server.port=8083
start "" /B java -jar target\spring-boot-complete-0.0.1-SNAPSHOT.jar --spring.profiles.active=lb   --server.port=8080

test start:
curl.exe -i http://localhost:8080/kv/hello
curl.exe -i http://localhost:8080/kv
curl.exe -i -X PUT "http://localhost:8080/kv/hello" -H "Content-Type: text/plain" --data "world"

Hit concurrency test:
Run the main function in Hitter.java