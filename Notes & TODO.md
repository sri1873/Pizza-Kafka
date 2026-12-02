
## Future Works I am thinking to do when i get time ---> Pizza Kafka
	
	Major Work
		- Add TestContainers and tests
		- Add a Github Actions Pipeline 
		- Deploy in OCI’s Always Free tier
		- Add Grafana and do load testing
		- Add mock payment with idempotency
		- MAJOR CLEANUP WITH COMMENTS
		- Simulation
	Minor Work
		- Check geolocation handling @ redis and check what to store in DB
		- Kafka Retry
		- ERROR handle
		- Item API
		- Rider assignment retry

## Project Deliverables for v2.0
	
	Backend
		- DONE----Set up swagger
		- DONE----Create User
		- DONE----Storing and showing past orders to customers
		- DONE----RESPONSE DTOs
		- DONE----Order by status
		- DONE----Rider assign logic
		- Reduce dependecy over Restaurent service
		- Refactor files and have single responsibility
		
	FrontEnd
		- Update images and colors
		- Storing and showing past orders to customers
		- Storing a riders assigned status so order survives during refresh
		- Show Order details to rider while pickup request
		- Map Box UI for adding address
		- Update Api requests according to new entity and Dtos


## Problems I faced. 
1. Adding a Junction table called order items. to solve the fact of not having duplicate items. in the master item table
2. Wanted to have a universal notification object but was sending the entire entity as sse notification...solution thought to have duplicate notification services for each but researched a bit to find Java Generic classes
	
		Restaurent is sending pub to 
		customer (listens) mainly order updates
			sends notification of the entire order obj to keep track of just status.
			
		rider...(listens) order updates but only when ready for pickup
			takes order object -> gets all riders and assigns one to the order object
			basically needs order object so can i make a repo call.
			also send notification to rider to ask if he wants order.
			
3. **Problem** : i can create a kafka message object with only ids and make a db call in the service instead of sending the whole object in kafka. but while sending a notification to frontend with sse...i might have to send the entire object which is only taking solving part the issue. customer only needs order id and status probably but rider needs more details about the order...sending different objects to both means. i am thinking to find a universal notification object that can be used by both without sending the entire order object....the rider needs to know where to drop the order and price(but no price module rn so its ok) for user i can just add status to notification but im unable to think of a workaround for rider
			
	Is importing restaurent service just to fetch order from db correct	
		To seperate flow riders need to fetch from restaurent using a rest template.		
	
## Kafka Flow 
	order placed (restaurent service pubs)
		- consumed by customer service to send order update notifications
		- consumed by riders to only check if OrderStatus.READY_FOR_PICKUP
	Rider publishes status updates consumed by customers
	Restaurent publishes status updates consumed by customers

## Misc	
	Customer needs status updates...
		orderId
		orderStatus
		riderId
		lastUpdated
		
		
	Mismatch between frontend recieved event object and backend sent object
	in both customer notificatin and rider notification generic data is not getting set
		Address dto block

	Async doesnt work in private and same class -> removed async implemented a different logic to assign riders
	Kafka topics must be divided by responsibilities

	Rider
		Divide kafka broadcast by status.
		retry order assignment

# Claude Review 
I reviewed the backend’s source, configuration, tests, and README. **The main stability work is to make the order lifecycle reliable, secure the API, and make local setup reproducible.**

### Fix before calling it a stable dev project

1. **Make order updates safe and consistent.** Order creation uses unchecked lookups for users and items, and status updates silently do nothing when an order is missing; rider consumers and actions also dereference missing records. Validate requests, return clear HTTP errors, enforce allowed status transitions, and authorize each action against the order and user. (`RestaurantService.java:39-53, 62-72`; `RiderService.java:42-71`; `RiderController.java:31-54`)

2. **Correct Kafka event ordering and delivery.** Producers use the constant `"orderId"` as the key rather than the actual order ID, so the README’s per-order partition-ordering guarantee does not hold. Database saves and Kafka sends are also separate operations, so an event can be lost if publishing fails after a save. Use the order ID as the key, then add an outbox or equivalent reliable publishing approach, plus retry/DLT handling and idempotent consumers. (`RestaurantService.java:54, 68-70`; `RiderService.java:71, 91, 102`; `README.md:70-76`)

3. **Fix rider assignment and location expiry.** The rider consumer sends offers to every nearby available rider, rather than performing the sequential assignment described in the README; acceptance has no atomic check to prevent two riders claiming the same order. Also, location updates expire a rider-named Redis key, not the `active_riders` geospatial set, so stale locations can remain. Implement atomic assignment and real expiry/removal, and guard against missing location results. (`RiderService.java:42-59, 62-72`; `RiderLocationService.java:22-43`; `README.md:76-91`)

4. **Validate and secure the API.** Request DTOs lack validation, and endpoints accept caller-supplied user/rider IDs without demonstrated authentication or ownership checks. Restrict WebSocket origins instead of allowing `"*"`, and narrow Kafka’s trusted deserialization packages. Add authentication, role/ownership authorization, and validation for required fields, quantities, prices, and coordinates. (`WebSocketConfig.java:18-19`; `application.yml:34-38`; request handling in `RestaurantController.java` and `RiderController.java`)

5. **Make persistence and configuration reproducible.** `application.yml` contains a hard-coded database credential, enables schema auto-updates and SQL logging, and targets PostgreSQL, while the README describes H2. The Compose file provides Kafka and Redis but not PostgreSQL, so a fresh dev setup is incomplete. Move settings to environment/profile configuration, use migrations, and align the database setup and documentation. (`application.yml:3-17`; `kafka-compose.yml:1-29`; `README.md:116-153`)

6. **Fix user/address and order-history behavior.** `UserService` initializes addresses with a fixed-size empty list and later adds to it, which can fail; `CustomerService.createUser` ignores its ID argument. Delivered orders are not marked inactive, although past-order queries depend on inactive orders. Correct these lifecycle paths and add tests for them. (`UserService.java:25-53`; `CustomerService.java:42-45`; `RiderService.java:81-92`; `RestaurantRepository.java:31-35`)

### Improvements for the next version

- Add service, controller, persistence, and Kafka integration tests; the existing application test only checks context startup, and the controller test is commented out. (`LearnApplicationTests.java:6-10`; `CustomerControllerTest.java:1-13`)
- Replace `double` for prices with a decimal money type, and persist the price charged on each order item. Store roles as strings rather than enum ordinals. (`Item.java:21-23`; `User.java:21-27`; `OrderItem.java:27-32`)
- Improve notification reliability: emitters and the last notification are held only in process memory, one emitter per user overwrites another, and send failures are swallowed. Add logging, robust cleanup, and a shared or durable mechanism if multiple instances are expected. (`NotificationService.java:14-47`)
- Align dependencies and docs: the Spring Boot parent and test starter specify different versions, and the README’s described four-microservice/one-topic architecture does not match the single Spring Boot app and two topic constants in this backend. Choose and document the intended architecture. (`pom.xml:5-9, 93-103`; `KafkaTopics.java:3-10`; `README.md:3-4, 50, 116-119`)
- Pin Kafka and Redis container versions, add health checks and persistence where appropriate, and correct the documented Compose startup command so a new developer can start the required services reliably. (`kafka-compose.yml:3-7, 25-29`; `README.md:135-153`)