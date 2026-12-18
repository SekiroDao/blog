A self-developed complete project over two months, featuring work publishing, chat interaction, 
online status, likes and comments, agent dialogue. Though small in scale, 
it offers relatively comprehensive functionality for reference. It includes frontend (React), 
backend (Java + SpringBoot + Redis + RabbitMQ + MyBatis-Plus), and agent modules (built with Python + LangGraph). Key features: 
- Page view tracking via RabbitMQ async import to achieve peak shaving  - Agent employs the reAct paradigm twice (tool invocation loop, evaluation loop)
- - WebClient handles cross-domain requests  - PostgreSQL stores short-term and long-term memories with retrieval-based access
  - The project is divided into three repositories. 
This is the Java backend core, while other components reside in my additional two repositories
