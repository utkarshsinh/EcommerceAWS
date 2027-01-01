package com.myorg;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import software.amazon.awscdk.App;
import software.amazon.awscdk.AppProps;
import software.amazon.awscdk.Environment;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.assertions.Capture;
import software.amazon.awscdk.assertions.Template;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotEquals;

class ECommerceEcsCdkTest {
    private static Template network;
    private static Template products;

    @BeforeAll
    static void synthesize() {
        App app = new App(AppProps.builder().outdir("target/cdk-test").build());
        ECommerceEcsCdkApp.defineStacks(app, Environment.builder().build());

        // The listeners belong to their load balancers, both in the Nlb stack.
        network = Template.fromStack((Stack) app.getNode().findChild("Nlb"));
        products = Template.fromStack((Stack) app.getNode().findChild("ProductsService"));
    }

    @Test
    void bothLoadBalancersStayInternalAndListenOn8080() {
        String lb = "AWS::ElasticLoadBalancingV2::LoadBalancer";
        String listener = "AWS::ElasticLoadBalancingV2::Listener";
        network.resourceCountIs(lb, 2);
        network.hasResourceProperties(lb, Map.of("Type", "network", "Scheme", "internal"));
        network.hasResourceProperties(lb, Map.of("Type", "application", "Scheme", "internal"));
        network.hasResourceProperties(listener, Map.of("Protocol", "TCP", "Port", 8080));
        network.hasResourceProperties(listener, Map.of("Protocol", "HTTP", "Port", 8080));
        network.hasResourceProperties("AWS::ElasticLoadBalancingV2::TargetGroup", Map.of(
                "Protocol", "HTTP", "Port", 8080, "HealthCheckPath", "/actuator/health"));
    }

    @Test
    void productsTaskExposesTheConfiguredServerPort() {
        products.hasResourceProperties("AWS::ECS::TaskDefinition", Map.of(
                "Cpu", "512", "Memory", "1024",
                "RequiresCompatibilities", List.of("FARGATE"),
                "ContainerDefinitions", List.of(Map.of(
                        "Name", "productsService",
                        "Environment", List.of(Map.of("Name", "SERVER_PORT", "Value", "8080")),
                        "PortMappings", List.of(Map.of("ContainerPort", 8080, "Protocol", "tcp"))))));
    }

    @Test
    void bothTargetGroupsReachTheSameFargateService() {
        Capture first = new Capture();
        Capture second = new Capture();
        products.hasResourceProperties("AWS::ECS::Service", Map.of(
                "LaunchType", "FARGATE", "DesiredCount", 2,
                "LoadBalancers", List.of(
                        Map.of("ContainerName", "productsService", "ContainerPort", 8080, "TargetGroupArn", first),
                        Map.of("ContainerName", "productsService", "ContainerPort", 8080, "TargetGroupArn", second))));
        assertNotEquals(first.asObject(), second.asObject());
    }
}
